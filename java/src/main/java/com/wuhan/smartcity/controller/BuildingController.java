package com.wuhan.smartcity.controller;

import com.wuhan.smartcity.cache.CacheKeys;
import com.wuhan.smartcity.cache.CacheService;
import com.wuhan.smartcity.common.ApiResponse;
import com.wuhan.smartcity.common.BadRequestException;
import com.wuhan.smartcity.common.GeoJsonUtil;
import com.wuhan.smartcity.common.NotFoundException;
import com.wuhan.smartcity.dto.BuildingRequest;
import com.wuhan.smartcity.entity.Building;
import com.wuhan.smartcity.mapper.BuildingMapper;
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

/** 建筑接口：/api/Wuhan_Buildings */
@RestController
public class BuildingController {

    private final BuildingMapper buildingMapper;
    private final CacheService cacheService;

    public BuildingController(BuildingMapper buildingMapper, CacheService cacheService) {
        this.buildingMapper = buildingMapper;
        this.cacheService = cacheService;
    }

    /** GET /api/Wuhan_Buildings/  可选过滤 ?Elevation=xx */
    @GetMapping({"/api/Wuhan_Buildings", "/api/Wuhan_Buildings/"})
    public ApiResponse list(@RequestParam(value = "Elevation", required = false) Integer elevation) {
        String cacheKey = CacheKeys.buildingsList(elevation);
        Object value = cacheService.getOrLoad(cacheKey, () -> {
            List<Building> records = buildingMapper.select(null, elevation);
            return records.isEmpty() ? CacheService.EMPTY : toFeatureCollection(records);
        });
        if (value == CacheService.EMPTY) {
            return ApiResponse.ok(toFeatureCollection(List.of()));
        }
        return ApiResponse.ok(value);
    }

    /** GET /api/Wuhan_Buildings/{id}  与 Python 一致，同样返回 FeatureCollection（0 或 1 条） */
    @GetMapping("/api/Wuhan_Buildings/{id}")
    public ApiResponse detail(@PathVariable Integer id) {
        String cacheKey = CacheKeys.buildingDetail(id);
        Object value = cacheService.getOrLoad(cacheKey, () -> {
            List<Building> records = buildingMapper.select(id, null);
            return records.isEmpty() ? CacheService.EMPTY : toFeatureCollection(records);
        });
        if (value == CacheService.EMPTY) {
            return ApiResponse.ok(toFeatureCollection(List.of()));
        }
        return ApiResponse.ok(value);
    }

    /** POST /api/Wuhan_Buildings/ */
    @PostMapping({"/api/Wuhan_Buildings", "/api/Wuhan_Buildings/"})
    public ApiResponse create(@RequestBody BuildingRequest request) {
        if (request.getElevation() == null || request.getGeom() == null) {
            throw new BadRequestException("Elevation 与 geom 为必填项");
        }

        int id = buildingMapper.maxId() + 1;
        buildingMapper.insert(id, request.getElevation(), GeoJsonUtil.write(request.getGeom()));
        evictCache();

        Building saved = buildingMapper.select(id, null).get(0);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("id", saved.getId());
        data.put("Elevation", saved.getElevation());
        data.put("geojson", saved.getGeojson());
        return ApiResponse.ok(data);
    }

    /** DELETE /api/Wuhan_Buildings/{id} */
    @DeleteMapping("/api/Wuhan_Buildings/{id}")
    public ApiResponse delete(@PathVariable Integer id) {
        if (buildingMapper.deleteById(id) == 0) {
            throw new NotFoundException("id not found");
        }
        evictCache();

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("deleted", id);
        return ApiResponse.ok(data);
    }

    /** 写操作后清理建筑列表/详情及空间查询缓存 */
    private void evictCache() {
        cacheService.evict(CacheKeys.BUILDINGS_PATTERN, CacheKeys.SPATIAL_PATTERN);
    }

    private Map<String, Object> toFeatureCollection(List<Building> records) {
        List<Map<String, Object>> features = new ArrayList<>(records.size());
        for (Building record : records) {
            Map<String, Object> properties = new LinkedHashMap<>();
            properties.put("id", record.getId());
            properties.put("Elevation", record.getElevation());
            features.add(GeoJsonUtil.feature(properties, GeoJsonUtil.readGeometry(record.getGeojson())));
        }
        return GeoJsonUtil.featureCollection(features);
    }
}
