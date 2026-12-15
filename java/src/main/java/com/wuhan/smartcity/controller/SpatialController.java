package com.wuhan.smartcity.controller;

import com.wuhan.smartcity.cache.CacheKeys;
import com.wuhan.smartcity.cache.CacheService;
import com.wuhan.smartcity.common.ApiResponse;
import com.wuhan.smartcity.common.BadRequestException;
import com.wuhan.smartcity.common.GeoJsonUtil;
import com.wuhan.smartcity.entity.Building;
import com.wuhan.smartcity.entity.Event;
import com.wuhan.smartcity.entity.Road;
import com.wuhan.smartcity.mapper.BuildingMapper;
import com.wuhan.smartcity.mapper.EventMapper;
import com.wuhan.smartcity.mapper.RoadMapper;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import com.wuhan.smartcity.mapper.HospitalPoisMapper;
import com.wuhan.smartcity.entity.HospitalPois;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 空间查询接口：/api/spatial/bbox（PostGIS ST_MakeEnvelope + ST_Intersects） */
@RestController
public class SpatialController {

    private final EventMapper eventMapper;
    private final RoadMapper roadMapper;
    private final BuildingMapper buildingMapper;
    private final CacheService cacheService;
    private final HospitalPoisMapper hospitalPoisMapper;

    public SpatialController(EventMapper eventMapper, RoadMapper roadMapper,
                             BuildingMapper buildingMapper, CacheService cacheService,
                             HospitalPoisMapper hospitalPoisMapper) {
        this.eventMapper = eventMapper;
        this.roadMapper = roadMapper;
        this.buildingMapper = buildingMapper;
        this.cacheService = cacheService;
        this.hospitalPoisMapper = hospitalPoisMapper;
    }

    /** GET /api/spatial/bbox?minx=&miny=&maxx=&maxy=&layer=events&limit=1000 */
    @GetMapping("/api/spatial/bbox")
    public ApiResponse bbox(@RequestParam("minx") double minx,
                            @RequestParam("miny") double miny,
                            @RequestParam("maxx") double maxx,
                            @RequestParam("maxy") double maxy,
                            @RequestParam(value = "layer", defaultValue = "events") String layer,
                            @RequestParam(value = "limit", defaultValue = "1000") int limit) {
        if (minx >= maxx || miny >= maxy) {
            throw new BadRequestException("bbox 不合法：需满足 minx < maxx 且 miny < maxy");
        }
        if (limit < 1 || limit > 5000) {
            throw new BadRequestException("limit 需在 1~5000 之间");
        }
        if (!"events".equals(layer) && !"roads".equals(layer) && !"buildings".equals(layer)) {
            throw new BadRequestException("layer 仅支持 events / roads / buildings");
        }

        String cacheKey = CacheKeys.bbox(layer, minx, miny, maxx, maxy, limit);
        Object value = cacheService.getOrLoad(cacheKey, () -> {
            Map<String, Object> data = switch (layer) {
                case "events" -> eventsByBbox(minx, miny, maxx, maxy, limit);
                case "roads" -> roadsByBbox(minx, miny, maxx, maxy, limit);
                case "pois" -> poisByBbox(minx, miny, maxx, maxy, limit);
                default -> buildingsByBbox(minx, miny, maxx, maxy, limit);
            };
            List<?> features = (List<?>) data.get("features");
            return (features == null || features.isEmpty()) ? CacheService.EMPTY : data;
        });
        if (value == CacheService.EMPTY) {
            return ApiResponse.ok(GeoJsonUtil.featureCollection(new ArrayList<>()));
        }
        return ApiResponse.ok(value);
    }

    private Map<String, Object> eventsByBbox(double minx, double miny, double maxx, double maxy, int limit) {
        List<Event> records = eventMapper.selectByBbox(minx, miny, maxx, maxy, limit);
        List<Map<String, Object>> features = new ArrayList<>(records.size());
        for (Event record : records) {
            Map<String, Object> properties = new LinkedHashMap<>();
            properties.put("id", record.getId());
            properties.put("name", record.getName());
            properties.put("level", record.getLevel());
            properties.put("car_num", record.getCarNum());
            properties.put("phone", record.getPhone());
            properties.put("event_num", record.getEventNum());
            properties.put("area", record.getArea());
            properties.put("status", record.getStatus());
            properties.put("occurred_at", record.getOccurredAT());
            features.add(GeoJsonUtil.feature(properties, GeoJsonUtil.readGeometry(record.getGeojson())));
        }
        return GeoJsonUtil.featureCollection(features);
    }

    private Map<String, Object> roadsByBbox(double minx, double miny, double maxx, double maxy, int limit) {
        List<Road> records = roadMapper.selectByBbox(minx, miny, maxx, maxy, limit);
        List<Map<String, Object>> features = new ArrayList<>(records.size());
        for (Road record : records) {
            Map<String, Object> properties = new LinkedHashMap<>();
            properties.put("id", record.getId());
            properties.put("osm_id", record.getOsmId());
            properties.put("name", record.getName());
            properties.put("type", record.getType());
            features.add(GeoJsonUtil.feature(properties, GeoJsonUtil.readGeometry(record.getGeojson())));
        }
        return GeoJsonUtil.featureCollection(features);
    }

    private Map<String, Object> buildingsByBbox(double minx, double miny, double maxx, double maxy, int limit) {
        List<Building> records = buildingMapper.selectByBbox(minx, miny, maxx, maxy, limit);
        List<Map<String, Object>> features = new ArrayList<>(records.size());
        for (Building record : records) {
            Map<String, Object> properties = new LinkedHashMap<>();
            properties.put("id", record.getId());
            properties.put("Elevation", record.getElevation());
            features.add(GeoJsonUtil.feature(properties, GeoJsonUtil.readGeometry(record.getGeojson())));
        }
        return GeoJsonUtil.featureCollection(features);
    }
    private Map<String, Object> poisByBbox(double minx, double miny, double maxx, double maxy, int limit) {
        List<HospitalPois> records = hospitalPoisMapper.selectByBbox(minx, miny, maxx, maxy, limit);
        List<Map<String, Object>> features = new ArrayList<>(records.size());
        for (HospitalPois record : records) {
            Map<String, Object> properties = new LinkedHashMap<>();
            properties.put("id", record.getId());
            properties.put("name", record.getName());
            properties.put("type", record.getType());
            properties.put("grade", record.getGrade());
            properties.put("area", record.getArea());
            features.add(GeoJsonUtil.feature(properties, GeoJsonUtil.readGeometry(record.getGeojson())));
    }
    return GeoJsonUtil.featureCollection(features);
}

}
