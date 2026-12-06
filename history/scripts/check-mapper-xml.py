import os
import re
import sys
import xml.etree.ElementTree as ET

# 校验 MyBatis XML 与 Mapper 接口的一致性：
#   1) namespace 必须对应一个真实存在的接口
#   2) 每个 XML statement id 必须有同名接口方法
#   3) 每个接口方法必须有对应 statement（否则运行期报 BindingException）
#   4) resultType 指向的类必须能加载到
# 这个脚本解决的问题是：XML 写错只有启动或调用时才报错，编译期完全不检查。

ROOT = os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))), "backend")
JAVA_ROOT = os.path.join(ROOT, "teamcollab-service", "src", "main", "java")
POJO_ROOT = os.path.join(ROOT, "teamcollab-pojo", "src", "main", "java")
XML_ROOT = os.path.join(ROOT, "teamcollab-service", "src", "main", "resources", "mapper")
NS = {"m": "http://mybatis.org/dtd/mybatis-3-mapper.dtd"}

errors = []
warnings = []


def collect_java_files(base):
    result = {}
    for dirpath, _, filenames in os.walk(base):
        for name in filenames:
            if not name.endswith(".java"):
                continue
            path = os.path.join(dirpath, name)
            with open(path, encoding="utf-8") as f:
                text = f.read()
            pkg = re.search(r"^package\s+([\w.]+);", text, re.M)
            if not pkg:
                continue
            fqcn = pkg.group(1) + "." + name[:-5]
            result[fqcn] = text
    return result


java_classes = {}
java_classes.update(collect_java_files(JAVA_ROOT))
java_classes.update(collect_java_files(POJO_ROOT))

methods_by_class = {}
for fqcn, text in java_classes.items():
    body = re.search(r"interface\s+\w+[^{]*\{(.*)\}", text, re.S)
    if not body:
        continue
    names = set()
    for line in body.group(1).splitlines():
        line = line.strip()
        # 接口里可能内嵌投影类（如 Contact），遇到 class 声明就停止解析方法
        if line.startswith("class ") or line.startswith("public class "):
            break
        if not line or line.startswith("//") or line.startswith("*") or line.startswith("/*"):
            continue
        m = re.match(r"^(?:@\w+(?:\(.*\))?\s*)?[\w<>\[\],.?\s]+\s+(\w+)\s*\(", line)
        if m:
            names.add(m.group(1))
    methods_by_class[fqcn] = names

xml_statements = {}
for dirpath, _, filenames in os.walk(XML_ROOT):
    for name in filenames:
        if not name.endswith(".xml"):
            continue
        path = os.path.join(dirpath, name)
        try:
            tree = ET.parse(path)
        except ET.ParseError as e:
            errors.append(f"[XML 语法] {name}: {e}")
            continue
        root = tree.getroot()
        namespace = root.get("namespace")
        if namespace not in java_classes:
            errors.append(f"[namespace] {name}: 找不到接口 {namespace}")
            continue
        ids = {}
        for child in root:
            tag = child.tag.split("}")[-1]
            if tag in ("select", "insert", "update", "delete"):
                ids[child.get("id")] = tag
                rt = child.get("resultType")
                if rt and "." in rt and "<" not in rt:
                    base = rt.split("$")[0]
                    # java.* 是 JDK 自带类型，不必在源码里查找
                    if not base.startswith("java.") and base not in java_classes:
                        errors.append(f"[resultType] {name}#{child.get('id')}: 找不到类 {base}")
        xml_statements[namespace] = (name, ids)

for namespace, (name, ids) in xml_statements.items():
    java_methods = methods_by_class.get(namespace, set())
    for sid in ids:
        if sid not in java_methods:
            errors.append(f"[多余 statement] {name}#{sid}: 接口 {namespace} 没有同名方法")
    for method in java_methods:
        if method not in ids:
            errors.append(f"[缺少 statement] {namespace}.{method}: {name} 里没有对应 SQL")

# 接口存在但没有 XML 的，除了纯注解/无 SQL 的辅助接口都提示出来
for fqcn, methods in methods_by_class.items():
    if not methods:
        continue
    if fqcn.startswith("com.teamcollab.mapper") and fqcn not in xml_statements:
        errors.append(f"[缺少 XML] {fqcn}: 有方法但没有任何 XML 映射")

if warnings:
    print("警告：")
    for w in warnings:
        print("  -", w)
if errors:
    print(f"发现 {len(errors)} 处问题：")
    for e in errors:
        print("  -", e)
    sys.exit(1)
print(f"OK：{len(xml_statements)} 个 XML 与 Mapper 接口全部一致")
