package vn.edu.stu.portal.config;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;

import java.io.IOException;
import java.io.InputStream;
import java.util.Collections;
import java.util.Map;
import java.util.TimeZone;

/**
 * Shared Jackson ObjectMapper configured with Asia/Ho_Chi_Minh (+07:00) ISO-8601 formatting.
 */
public final class JsonUtil {

    private static final ObjectMapper MAPPER = createMapper();

    private JsonUtil() {
    }

    private static ObjectMapper createMapper() {
        ObjectMapper mapper = new ObjectMapper();
        mapper.registerModule(new JavaTimeModule());
        mapper.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        mapper.configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
        mapper.setTimeZone(TimeZone.getTimeZone(TimeUtil.ZONE_VN));
        return mapper;
    }

    public static ObjectMapper mapper() {
        return MAPPER;
    }

    public static String toJson(Object value) {
        if (value == null) {
            return "null";
        }
        try {
            return MAPPER.writeValueAsString(value);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Failed to serialize JSON", e);
        }
    }

    public static <T> T fromJson(String json, Class<T> clazz) throws IOException {
        return MAPPER.readValue(json, clazz);
    }

    public static <T> T fromJson(InputStream is, Class<T> clazz) throws IOException {
        return MAPPER.readValue(is, clazz);
    }

    public static <T> T fromJson(String json, TypeReference<T> typeRef) throws IOException {
        return MAPPER.readValue(json, typeRef);
    }

    public static Map<String, Object> fromJsonToMap(InputStream is) throws IOException {
        if (is == null) {
            return Collections.emptyMap();
        }
        byte[] bytes = is.readAllBytes();
        if (bytes.length == 0) {
            return Collections.emptyMap();
        }
        return MAPPER.readValue(bytes, new TypeReference<Map<String, Object>>() {});
    }

    public static Map<String, Object> fromJsonToMap(String json) throws IOException {
        if (json == null || json.isBlank()) {
            return Collections.emptyMap();
        }
        return MAPPER.readValue(json, new TypeReference<Map<String, Object>>() {});
    }
}
