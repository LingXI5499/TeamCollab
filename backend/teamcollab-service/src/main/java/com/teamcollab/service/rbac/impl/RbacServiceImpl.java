package com.teamcollab.service.rbac.impl;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.teamcollab.constant.AuthConstant;
import com.teamcollab.constant.RedisKeyConstant;
import com.teamcollab.context.LoginUser;
import com.teamcollab.exception.BusinessException;
import com.teamcollab.mapper.rbac.RbacMapper;
import com.teamcollab.pojo.vo.MenuNodeVO;
import com.teamcollab.pojo.vo.PermissionSetVO;
import com.teamcollab.security.PermissionLoader;
import com.teamcollab.service.rbac.RbacService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

// 三域 RBAC 实现，同时作为阶段 0 占位 PermissionLoader 的真实替换
@Service
public class RbacServiceImpl implements RbacService, PermissionLoader {

    private static final Logger log = LoggerFactory.getLogger(RbacServiceImpl.class);

    private static final String PLATFORM_SUPER_ADMIN = "PLATFORM_SUPER_ADMIN";
    private static final Duration PERM_CACHE_TTL = Duration.ofMinutes(10);

    private final RbacMapper rbacMapper;
    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;

    public RbacServiceImpl(RbacMapper rbacMapper,
                           StringRedisTemplate redisTemplate,
                           ObjectMapper objectMapper) {
        this.rbacMapper = rbacMapper;
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
    }

    @Override
    public Set<String> load(String principalType, Long principalId, Long tenantId) {
        if (AuthConstant.PRINCIPAL_PLATFORM.equals(principalType)) {
            return new LinkedHashSet<>(loadPlatformPermissions(principalId));
        }
        if (tenantId == null) {
            return new LinkedHashSet<>();
        }
        Long memberId = resolveMemberId(tenantId, principalId);
        if (memberId == null) {
            return new LinkedHashSet<>();
        }
        return new LinkedHashSet<>(loadTenantPermissions(tenantId, memberId));
    }

    @Override
    public long rbacVersion(Long tenantId) {
        if (tenantId == null) {
            return 0L;
        }
        try {
            String value = redisTemplate.opsForValue().get(RedisKeyConstant.rbacVersion(tenantId));
            return value == null ? 0L : Long.parseLong(value);
        } catch (RuntimeException e) {
            log.warn("读取 RBAC 版本失败，按 0 处理 tenantId={}", tenantId);
            return 0L;
        }
    }

    @Override
    public void bumpRbacVersion(Long tenantId) {
        if (tenantId == null) {
            return;
        }
        try {
            redisTemplate.opsForValue().increment(RedisKeyConstant.rbacVersion(tenantId));
        } catch (RuntimeException e) {
            log.warn("递增 RBAC 版本失败 tenantId={}", tenantId);
        }
    }

    @Override
    public PermissionSetVO permissionSet(LoginUser current, Long projectId) {
        PermissionSetVO result = new PermissionSetVO();
        result.setPrincipalType(current.getPrincipalType());
        result.setTenantRoles(new ArrayList<>());
        result.setProjectRoles(new ArrayList<>());

        if (AuthConstant.PRINCIPAL_PLATFORM.equals(current.getPrincipalType())) {
            List<String> roles = rbacMapper.selectPlatformRoleCodes(current.getPrincipalId());
            Set<String> permissions = new LinkedHashSet<>(loadPlatformPermissions(current.getPrincipalId()));
            result.setTenantRoles(roles);
            result.setPermissions(permissions);
            result.setDataScope("ALL");
            result.setRbacVersion(0L);
            return result;
        }

        if (current.getTenantId() == null) {
            throw BusinessException.forbidden("当前会话不属于任何团队");
        }
        Long memberId = current.getTenantMemberId() != null
                ? current.getTenantMemberId()
                : resolveMemberId(current.getTenantId(), current.getPrincipalId());
        if (memberId == null) {
            throw BusinessException.forbidden("你不在该团队");
        }

        long version = rbacVersion(current.getTenantId());
        List<String> tenantRoles = rbacMapper.selectTenantRoleCodes(memberId);
        Set<String> permissions = new LinkedHashSet<>(loadTenantPermissions(current.getTenantId(), memberId));
        List<String> projectRoles = new ArrayList<>();
        String dataScope = "TENANT";

        if (projectId != null) {
            if (rbacMapper.selectProjectMemberId(projectId, memberId) == null) {
                // 项目级越权与项目不存在返回同一个 403，避免探测
                throw BusinessException.forbidden("无权限");
            }
            projectRoles = rbacMapper.selectProjectRoleCodes(projectId, memberId);
            permissions.addAll(loadProjectPermissions(current.getTenantId(), projectId, memberId));
            dataScope = "PROJECT";
        }

        result.setTenantRoles(tenantRoles);
        result.setProjectRoles(projectRoles);
        result.setPermissions(permissions);
        result.setDataScope(dataScope);
        result.setRbacVersion(version);
        return result;
    }

    @Override
    public List<MenuNodeVO> menuTree(LoginUser current, Long projectId) {
        List<MenuNodeVO> nodes = new ArrayList<>();
        if (AuthConstant.PRINCIPAL_PLATFORM.equals(current.getPrincipalType())) {
            List<String> roles = rbacMapper.selectPlatformRoleCodes(current.getPrincipalId());
            nodes = roles.contains(PLATFORM_SUPER_ADMIN)
                    ? rbacMapper.selectAllPlatformMenus()
                    : rbacMapper.selectPlatformMenus(current.getPrincipalId());
            return buildTree(nodes);
        }

        if (current.getTenantId() == null) {
            return nodes;
        }
        Long memberId = current.getTenantMemberId() != null
                ? current.getTenantMemberId()
                : resolveMemberId(current.getTenantId(), current.getPrincipalId());
        if (memberId == null) {
            return nodes;
        }
        nodes.addAll(rbacMapper.selectTenantMenus(memberId));
        if (projectId != null) {
            if (rbacMapper.selectProjectMemberId(projectId, memberId) == null) {
                throw BusinessException.forbidden("无权限");
            }
            nodes.addAll(rbacMapper.selectProjectMenus(projectId, memberId));
        }
        return buildTree(nodes);
    }

    @Override
    public Map<String, Boolean> checkPermissions(LoginUser current, List<String> permissions, Long projectId) {
        Set<String> owned = new LinkedHashSet<>();
        PermissionSetVO set = permissionSet(current, projectId);
        if (set.getPermissions() != null) {
            owned.addAll(set.getPermissions());
        }
        Map<String, Boolean> result = new LinkedHashMap<>();
        for (String permission : permissions) {
            result.put(permission, owned.contains(permission));
        }
        return result;
    }

    private Set<String> loadTenantPermissions(Long tenantId, Long memberId) {
        long version = rbacVersion(tenantId);
        String cacheKey = RedisKeyConstant.permTenant(tenantId, memberId);
        Set<String> cached = readCache(cacheKey, version);
        if (cached != null) {
            return cached;
        }
        Set<String> permissions = new LinkedHashSet<>(rbacMapper.selectTenantPermissions(memberId));
        writeCache(cacheKey, version, permissions);
        return permissions;
    }

    private Set<String> loadProjectPermissions(Long tenantId, Long projectId, Long memberId) {
        long version = rbacVersion(tenantId);
        String cacheKey = RedisKeyConstant.permProject(projectId, memberId);
        Set<String> cached = readCache(cacheKey, version);
        if (cached != null) {
            return cached;
        }
        Set<String> permissions = new LinkedHashSet<>(rbacMapper.selectProjectPermissions(projectId, memberId));
        writeCache(cacheKey, version, permissions);
        return permissions;
    }

    private Set<String> loadPlatformPermissions(Long adminId) {
        List<String> roles = rbacMapper.selectPlatformRoleCodes(adminId);
        // 平台超管权限恒等于 PLATFORM 全量，这是文档规定的硬规则
        List<String> permissions = roles.contains(PLATFORM_SUPER_ADMIN)
                ? rbacMapper.selectAllPlatformPermissions()
                : rbacMapper.selectPlatformPermissions(adminId);
        return new LinkedHashSet<>(permissions);
    }

    private Long resolveMemberId(Long tenantId, Long principalId) {
        Long memberId = rbacMapper.selectMemberId(tenantId, principalId);
        if (memberId != null) {
            return memberId;
        }
        // 兼容 PermissionLoader 文档里"传团队成员 ID"的调用方式
        return rbacMapper.selectMemberByIdInTenant(tenantId, principalId);
    }

    private Set<String> readCache(String key, long expectedVersion) {
        try {
            String json = redisTemplate.opsForValue().get(key);
            if (json == null) {
                return null;
            }
            JsonNode node = objectMapper.readTree(json);
            if (node.path("v").asLong(-1L) != expectedVersion) {
                return null;
            }
            JsonNode permissions = node.get("p");
            if (permissions == null || !permissions.isArray()) {
                return null;
            }
            List<String> values = objectMapper.convertValue(permissions, new TypeReference<List<String>>() {
            });
            return new LinkedHashSet<>(values);
        } catch (RuntimeException | java.io.IOException e) {
            log.warn("读取权限缓存失败，回源数据库 key={}", key);
            return null;
        }
    }

    private void writeCache(String key, long version, Set<String> permissions) {
        try {
            ObjectNode node = objectMapper.createObjectNode();
            node.put("v", version);
            ArrayNode array = node.putArray("p");
            for (String permission : permissions) {
                array.add(permission);
            }
            redisTemplate.opsForValue().set(key, objectMapper.writeValueAsString(node), PERM_CACHE_TTL);
        } catch (RuntimeException | com.fasterxml.jackson.core.JsonProcessingException e) {
            log.warn("写入权限缓存失败 key={}", key);
        }
    }

    private List<MenuNodeVO> buildTree(List<MenuNodeVO> nodes) {
        Map<Long, MenuNodeVO> indexed = new LinkedHashMap<>();
        for (MenuNodeVO node : nodes) {
            indexed.putIfAbsent(node.getId(), node);
        }
        List<MenuNodeVO> roots = new ArrayList<>();
        for (MenuNodeVO node : indexed.values()) {
            MenuNodeVO parent = node.getParentId() == null ? null : indexed.get(node.getParentId());
            if (parent == null || parent == node) {
                roots.add(node);
            } else {
                parent.getChildren().add(node);
            }
        }
        sortTree(roots);
        return roots;
    }

    private void sortTree(List<MenuNodeVO> nodes) {
        nodes.sort(Comparator
                .comparing((MenuNodeVO node) -> node.getSortNo() == null ? Integer.MAX_VALUE : node.getSortNo())
                .thenComparing(node -> node.getId() == null ? Long.MAX_VALUE : node.getId()));
        for (MenuNodeVO node : nodes) {
            sortTree(node.getChildren());
        }
    }
}
