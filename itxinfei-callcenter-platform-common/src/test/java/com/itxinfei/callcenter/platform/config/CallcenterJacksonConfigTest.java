package com.itxinfei.callcenter.platform.config;

import com.itxinfei.callcenter.platform.jackson.DateJacksonConverter;
import org.junit.jupiter.api.Test;
import org.springframework.boot.jackson.autoconfigure.JsonMapperBuilderCustomizer;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Date;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * HTTP JSON 全局定制回归：长整型阈值转字符串、日期时间格式、未知字段容忍、缩进输出。
 *
 * @author itxinfei（心飞为你飞）
 */
class CallcenterJacksonConfigTest {

    private ObjectMapper buildMapper() {
        CallcenterJacksonConfig config = new CallcenterJacksonConfig();
        DateJacksonConverter dateConverter = config.dateJacksonConverter();
        JsonMapperBuilderCustomizer customizer =
                config.callcenterJackson3Customizer(dateConverter, config.long2StringJacksonConverter());
        JsonMapper.Builder builder = JsonMapper.builder();
        customizer.customize(builder);
        return builder.build();
    }

    /** flexId 等 19 位 ID 必须转字符串，避免前端 JSON.parse 丢精度。 */
    @Test
    void serializesLongAboveThresholdAsString() throws Exception {
        ObjectMapper mapper = buildMapper();
        JsonNode node = mapper.readTree(mapper.writeValueAsString(Map.of("id", 1728752845331021824L)));
        assertTrue(node.get("id").isTextual(), node.toString());
        assertEquals("1728752845331021824", node.get("id").asString());
    }

    /** 短 Long（自增 id 等）保持数字形态，与历史报文一致。 */
    @Test
    void serializesShortLongAsNumber() throws Exception {
        ObjectMapper mapper = buildMapper();
        JsonNode node = mapper.readTree(mapper.writeValueAsString(Map.of("id", 1L)));
        assertTrue(node.get("id").isNumber(), node.toString());
        assertEquals(1L, node.get("id").asLong());
    }

    @Test
    void formatsLocalDateTimeWithSecondPrecision() throws Exception {
        ObjectMapper mapper = buildMapper();
        assertEquals("\"2021-03-03 22:34:20\"",
                mapper.writeValueAsString(LocalDateTime.of(2021, 3, 3, 22, 34, 20)));
    }

    @Test
    void formatsLocalDateAndTime() throws Exception {
        ObjectMapper mapper = buildMapper();
        assertEquals("\"2001-04-04\"", mapper.writeValueAsString(LocalDate.of(2001, 4, 4)));
        assertEquals("\"08:30:00\"", mapper.writeValueAsString(LocalTime.of(8, 30, 0)));
    }

    /** 入参方向：前端按 yyyy-MM-dd HH:mm:ss 上送日期时间。 */
    @Test
    void deserializesDateTimeFromString() throws Exception {
        ObjectMapper mapper = buildMapper();
        LocalDateTime value = mapper.readValue("\"2021-03-03 22:34:20\"", LocalDateTime.class);
        assertEquals(LocalDateTime.of(2021, 3, 3, 22, 34, 20), value);
        LocalDate date = mapper.readValue("\"2001-04-04\"", LocalDate.class);
        assertEquals(LocalDate.of(2001, 4, 4), date);
    }

    /** 未知字段容忍：老前端多传的字段不应导致反序列化失败。 */
    @Test
    void toleratesUnknownProperties() throws Exception {
        ObjectMapper mapper = buildMapper();
        Sample sample = mapper.readValue("{\"a\":1,\"unknown\":\"x\"}", Sample.class);
        assertEquals(1, sample.a);
    }

    /** 缩进输出：与原 Jackson 2 配置一致，响应带换行缩进。 */
    @Test
    void indentOutputEnabled() throws Exception {
        ObjectMapper mapper = buildMapper();
        String json = mapper.writeValueAsString(Map.of("a", 1, "b", 2));
        assertTrue(json.contains("\n"), json);
    }

    /** Date 反序列化兼容时间戳与时间字符串（原 DateJacksonConverter 行为）。 */
    @Test
    void deserializesDateFromTimestampAndText() throws Exception {
        ObjectMapper mapper = buildMapper();
        assertEquals(0L, mapper.readValue("0", Date.class).getTime());
        assertEquals(1000L, mapper.readValue("1000", Date.class).getTime());
        Date parsed = mapper.readValue("\"2021-03-03 22:34:20\"", Date.class);
        LocalDateTime ldt = LocalDateTime.ofInstant(parsed.toInstant(), ZoneId.systemDefault());
        assertEquals(LocalDateTime.of(2021, 3, 3, 22, 34, 20), ldt);
    }

    record Sample(int a) {
    }
}
