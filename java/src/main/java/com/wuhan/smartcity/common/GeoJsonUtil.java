package com.wuhan.smartcity.common;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.Geometry;
import org.locationtech.jts.io.geojson.GeoJsonReader;
import org.locationtech.jts.io.geojson.GeoJsonWriter;
import org.locationtech.jts.operation.valid.IsValidOp;
import org.locationtech.jts.operation.valid.TopologyValidationError;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * GeoJSON 组装工具，效果等同于 Python 后端 utils/respones.py 的 ok_geojson：
 * 每条记录 -> Feature(type/properties/geometry)，整体 -> FeatureCollection。
 */
public final class GeoJsonUtil {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private GeoJsonUtil() {
    }

    /** 把数据库返回的 GeoJSON 字符串解析成 JSON 节点 */
    public static JsonNode readGeometry(String geojson) {
        if (geojson == null) {
            return null;
        }
        try {
            return MAPPER.readTree(geojson);
        } catch (JsonProcessingException e) {
            throw new IllegalArgumentException("GeoJSON 解析失败", e);
        }
    }

    /**
     * 先用 JTS 校验请求体 geom 是否为合法 GeoJSON 几何，
     * 校验通过后再序列化成字符串，供 ST_GeomFromGeoJSON 使用。
     */
    public static String write(JsonNode node) {
        if (node == null) {
            return null;
        }
        validatePolygonRings(node);

        Geometry geometry;
        try {
            geometry = new GeoJsonReader().read(MAPPER.writeValueAsString(node));
        } catch (JsonProcessingException e) {
            throw new BadRequestException("geom 不是合法的 GeoJSON");
        } catch (Exception e) {
            throw new BadRequestException("geom 不是合法的 GeoJSON 几何：" + reason(e));
        }
        if (geometry.isEmpty()) {
            throw new BadRequestException("geom 不能是空几何");
        }
        IsValidOp validOp = new IsValidOp(geometry);
        TopologyValidationError error = validOp.getValidationError();
        if (error != null) {
            throw new BadRequestException("geom 几何无效：" + describeValidationError(error));
        }
        for (Coordinate coordinate : geometry.getCoordinates()) {
            double x = coordinate.x;
            double y = coordinate.y;
            if (!Double.isFinite(x) || !Double.isFinite(y)) {
                throw new BadRequestException("geom 坐标必须是有限数值");
            }
            if (x < -180 || x > 180 || y < -90 || y > 90) {
                throw new BadRequestException("geom 坐标超出经纬度范围：x∈[-180,180]，y∈[-90,90]");
            }
        }
        return new GeoJsonWriter().write(geometry);
    }

    /** 多边形环必须闭合且至少有 4 个点（3 个不同点 + 首尾重复） */
    private static void validatePolygonRings(JsonNode node) {
        JsonNode typeNode = node.get("type");
        JsonNode coordinates = node.get("coordinates");
        if (typeNode == null || coordinates == null || !coordinates.isArray()) {
            return;
        }
        String type = typeNode.asText();
        if ("Polygon".equals(type)) {
            validateRings(coordinates);
        } else if ("MultiPolygon".equals(type)) {
            for (JsonNode polygon : coordinates) {
                validateRings(polygon);
            }
        }
    }

    private static void validateRings(JsonNode rings) {
        if (rings == null || !rings.isArray()) {
            return;
        }
        for (JsonNode ring : rings) {
            if (!ring.isArray() || ring.size() < 4) {
                throw new BadRequestException("geom 多边形环至少需要 4 个点（首尾闭合）");
            }
            JsonNode first = ring.get(0);
            JsonNode last = ring.get(ring.size() - 1);
            if (!samePosition(first, last)) {
                throw new BadRequestException("geom 多边形环未闭合：第一个点与最后一个点必须相同");
            }
        }
    }

    private static boolean samePosition(JsonNode a, JsonNode b) {
        if (a == null || b == null || !a.isArray() || !b.isArray() || a.size() < 2 || b.size() < 2) {
            return false;
        }
        if (Math.abs(a.get(0).asDouble() - b.get(0).asDouble()) > 1e-9
                || Math.abs(a.get(1).asDouble() - b.get(1).asDouble()) > 1e-9) {
            return false;
        }
        if (a.size() >= 3 && b.size() >= 3) {
            return Math.abs(a.get(2).asDouble() - b.get(2).asDouble()) <= 1e-9;
        }
        return true;
    }

    private static String describeValidationError(TopologyValidationError error) {
        String message = error.getMessage() == null ? "" : error.getMessage();
        if (message.contains("Self-intersection")) {
            return "边自相交";
        }
        if (message.contains("Hole lies outside shell")) {
            return "内环（洞）不在外环内部";
        }
        if (message.contains("Nested holes") || message.contains("Hole lies inside a hole")) {
            return "内环不能互相嵌套";
        }
        if (message.contains("Ring is not closed")) {
            return "环未闭合";
        }
        if (message.contains("Disconnected interior")) {
            return "多边形内部不连通";
        }
        return message.isBlank() ? "违反 OGC 几何规则" : message;
    }

    private static String reason(Exception e) {
        String message = e.getMessage();
        if (message == null || message.isBlank()) {
            return "格式错误";
        }
        return message.length() > 120 ? message.substring(0, 120) : message;
    }

    public static Map<String, Object> feature(Map<String, Object> properties, JsonNode geometry) {
        Map<String, Object> feature = new LinkedHashMap<>();
        feature.put("type", "Feature");
        feature.put("properties", properties);
        feature.put("geometry", geometry);
        return feature;
    }

    public static Map<String, Object> featureCollection(List<Map<String, Object>> features) {
        Map<String, Object> collection = new LinkedHashMap<>();
        collection.put("type", "FeatureCollection");
        collection.put("features", features);
        return collection;
    }
}
