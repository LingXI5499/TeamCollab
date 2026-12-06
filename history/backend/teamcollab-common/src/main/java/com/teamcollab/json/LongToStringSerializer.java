package com.teamcollab.json;

import com.fasterxml.jackson.core.JsonGenerator;
import com.fasterxml.jackson.databind.JsonSerializer;
import com.fasterxml.jackson.databind.SerializerProvider;

import java.io.IOException;

/**
 * 把 {@code Long} 序列化为字符串。
 * <p>
 * 原因：雪花 ID 是 19 位，超出 JS 的 {@code Number.MAX_SAFE_INTEGER}（2^53 ≈ 9e15）。
 * 直接用 JSON number 返回，前端会丢掉末几位精度，导致"同一个 ID 查不到"。
 * <p>
 * 使用方式（二选一，推荐全局）：
 * <ol>
 *   <li>字段级：{@code @JsonSerialize(using = LongToStringSerializer.class)}</li>
 *   <li>全局：在 Jackson 的 ObjectMapper 上注册，凡是 Long 都转字符串（阶段 0 已配在 WebMvcConfig）</li>
 * </ol>
 * 前端一律按 string 处理，<b>不要</b>做数值运算。
 */
public class LongToStringSerializer extends JsonSerializer<Long> {

    @Override
    public void serialize(Long value, JsonGenerator gen, SerializerProvider serializers) throws IOException {
        if (value == null) {
            gen.writeNull();
        } else {
            gen.writeString(String.valueOf(value));
        }
    }
}
