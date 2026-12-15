package com.wuhan.smartcity.controller;

import com.wuhan.smartcity.cache.CacheKeys;
import com.wuhan.smartcity.cache.CacheService;
import com.wuhan.smartcity.common.ApiResponse;
import com.wuhan.smartcity.common.BadRequestException;
import com.wuhan.smartcity.common.GeoJsonUtil;
import com.wuhan.smartcity.common.NotFoundException;
import com.wuhan.smartcity.dto.HospitalPoisRequest;
import com.wuhan.smartcity.entity.HospitalPois;
import com.wuhan.smartcity.mapper.HospitalPoisMapper;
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

@RestController
public class HospitalPoisController {

    private final CacheService cacheService;
    private final HospitalPoisMapper hospitalPoisMapper;

    public HospitalPoisController(CacheService cacheService, HospitalPoisMapper hospitalPoisMapper) {
        this.cacheService = cacheService;
        this.hospitalPoisMapper = hospitalPoisMapper;
    }

    @GetMapping({"/api/Wuhan_hospitalpois", "/api/Wuhan_hospitalpois/"})
    public ApiResponse list(@RequestParam(value = "type", required = false) String type,
                            @RequestParam(value = "name", required = false) String name,
                            @RequestParam(value = "grade", required = false) String grade,
                            @RequestParam(value = "area", required = false) String area) {
    String cacheKey = CacheKeys.hospitalList(type, name, grade, area);
    Object value = cacheService.getOrLoad(cacheKey, () -> {
        List<HospitalPois> list = hospitalPoisMapper.select(null, type, name, grade, area);
          return list.isEmpty() ? CacheService.EMPTY : toFeatureCollection(list);
    });
    if (value == CacheService.EMPTY) {
       return ApiResponse.ok(toFeatureCollection(List.of()));
    }
        return ApiResponse.ok(value);
    }
    
    @GetMapping("/api/Wuhan_hospitalpois/{id}")
    public ApiResponse detail(@PathVariable Integer id) {
        // 从缓存中获取医院POI详情
        String cacheKey = CacheKeys.hospitalDetail(id);
        Object value = cacheService.getOrLoad(cacheKey, () -> {
            List<HospitalPois> list = hospitalPoisMapper.select(id, null, null, null, null);
            return list.isEmpty() ? CacheService.EMPTY : toFeatureCollection(list);
        });

        if (value == CacheService.EMPTY) {
            return ApiResponse.ok(toFeatureCollection(List.of()));
        }
        return ApiResponse.ok(value);
    }

    @PostMapping("/api/Wuhan_hospitalpois")
    public ApiResponse create(@RequestBody HospitalPoisRequest request) {
       if (request.getName() == null || request.getType() == null || request.getGeom() == null) {
           throw new BadRequestException("name, type, and geom are required");
       }
       int id = hospitalPoisMapper.maxId()+1;
       hospitalPoisMapper.insert(id, request.getName(), request.getType(), request.getGrade(), request.getArea(), GeoJsonUtil.write(request.getGeom()));
       evictCache();
       HospitalPois save = hospitalPoisMapper.select(id, null, null, null, null).get(0);
       Map<String, Object> data = new LinkedHashMap<>();
       data.put("id", save.getId());
       data.put("type", save.getType());
       data.put("name", save.getName());
       data.put("grade", save.getGrade());
       data.put("area", save.getArea());
       data.put("geojson", save.getGeojson());
       return ApiResponse.ok(data);
    }
    
    @DeleteMapping("/api/Wuhan_hospitalpois/{id}")
    public ApiResponse delete(@PathVariable Integer id) {
        if (hospitalPoisMapper.deleteById(id) == 0) {
            throw new NotFoundException("Hospital POI not found");
        }
        evictCache();
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("id", id);
        return ApiResponse.ok(data);
    }
        
    /** 写操作后清理 POI 列表/详情及空间查询缓存 */
    private void evictCache() {
        cacheService.evict(CacheKeys.HOSPITAL_PATTERN, CacheKeys.SPATIAL_PATTERN);
    }

    private Map<String, Object> toFeatureCollection(List<HospitalPois> records) {
        List<Map<String, Object>> features = new ArrayList<>(records.size());
        for (HospitalPois record : records) {
            Map<String, Object> properties = new LinkedHashMap<>();
            properties.put("id", record.getId());
            properties.put("type", record.getType());
            properties.put("name", record.getName());
            properties.put("grade", record.getGrade());
            properties.put("area", record.getArea());
            features.add(GeoJsonUtil.feature(properties, GeoJsonUtil.readGeometry(record.getGeojson())));
        }
        return GeoJsonUtil.featureCollection(features);
    }
}




