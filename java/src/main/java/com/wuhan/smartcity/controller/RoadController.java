package com.wuhan.smartcity.controller;

import com.wuhan.smartcity.cache.CacheKeys;
import com.wuhan.smartcity.cache.CacheService;
import com.wuhan.smartcity.common.ApiResponse;
import com.wuhan.smartcity.common.BadRequestException;
import com.wuhan.smartcity.common.GeoJsonUtil;
import com.wuhan.smartcity.common.NotFoundException;
import com.wuhan.smartcity.dto.RoadRequest;
import com.wuhan.smartcity.entity.Road;
import com.wuhan.smartcity.mapper.RoadMapper;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 道路接口：/api/Wuhan_roads */
@RestController
public class RoadController {

    private final RoadMapper roadMapper;
    private final CacheService cacheService;

    public RoadController(RoadMapper roadMapper, CacheService cacheService) {
        this.roadMapper = roadMapper;
        this.cacheService = cacheService;
    }

    /** GET /api/Wuhan_roads/  可选过滤 ?type=xx&name=xx */
    @GetMapping({"/api/Wuhan_roads", "/api/Wuhan_roads/"})
    public ApiResponse list(@RequestParam(value = "type", required = false) String type,
                            @RequestParam(value = "name", required = false) String name) {
        String cacheKey = CacheKeys.roadsList(type, name);
        Object value = cacheService.getOrLoad(cacheKey, () -> {
            List<Road> records = roadMapper.select(null, type, name);
            return records.isEmpty() ? CacheService.EMPTY : toFeatureCollection(records);
        });
        if (value == CacheService.EMPTY) {
            return ApiResponse.ok(toFeatureCollection(List.of()));
        }
        return ApiResponse.ok(value);
    }

    /** GET /api/Wuhan_roads/{id} */
    @GetMapping("/api/Wuhan_roads/{id}")
    public ApiResponse detail(@PathVariable Integer id) {
        String cacheKey = CacheKeys.roadDetail(id);
        Object value = cacheService.getOrLoad(cacheKey, () -> {
            List<Road> records = roadMapper.select(id, null, null);
            return records.isEmpty() ? CacheService.EMPTY : toFeatureCollection(records);
        });
        if (value == CacheService.EMPTY) {
            return ApiResponse.ok(toFeatureCollection(List.of()));
        }
        return ApiResponse.ok(value);
    }

    /** POST /api/Wuhan_roads/ */
    @PostMapping({"/api/Wuhan_roads", "/api/Wuhan_roads/"})
    public ApiResponse create(@RequestBody RoadRequest request) {
        if (request.getName() == null || request.getOsmId() == null
                || request.getType() == null || request.getGeom() == null) {
            throw new BadRequestException("name、osm_id、type、geom 为必填项");
        }

        int id = roadMapper.maxId() + 1;
        roadMapper.insert(id, request.getName(), request.getOsmId(),
                request.getType(), GeoJsonUtil.write(request.getGeom()));
        evictCache();

        Road saved = roadMapper.select(id, null, null).get(0);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("id", saved.getId());
        data.put("geojson", saved.getGeojson());
        data.put("osm_id", saved.getOsmId());
        data.put("name", saved.getName());
        data.put("type", saved.getType());
        return ApiResponse.ok(data);
    }

    /** DELETE /api/Wuhan_roads/{id} */
    @DeleteMapping("/api/Wuhan_roads/{id}")
    public ApiResponse delete(@PathVariable Integer id) {
        if (roadMapper.deleteById(id) == 0) {
            throw new NotFoundException("id not found");
        }
        evictCache();
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("deleted", id);
        return ApiResponse.ok(data);
    }

    /** 写操作后清理道路列表/详情及空间查询缓存 */
    private void evictCache() {
        cacheService.evict(CacheKeys.ROADS_PATTERN, CacheKeys.SPATIAL_PATTERN);
    }

    private Map<String, Object> toFeatureCollection(List<Road> records) {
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
}
