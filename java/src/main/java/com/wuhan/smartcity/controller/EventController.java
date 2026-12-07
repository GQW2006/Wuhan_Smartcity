package com.wuhan.smartcity.controller;

import com.wuhan.smartcity.cache.CacheKeys;
import com.wuhan.smartcity.cache.CacheService;
import com.wuhan.smartcity.common.ApiResponse;
import com.wuhan.smartcity.common.BadRequestException;
import com.wuhan.smartcity.common.GeoJsonUtil;
import com.wuhan.smartcity.common.NotFoundException;
import com.wuhan.smartcity.dto.EventRequest;
import com.wuhan.smartcity.entity.Event;
import com.wuhan.smartcity.mapper.EventMapper;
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
import java.util.UUID;

/** 交通事件接口：/api/Wuhan_events */
@RestController
public class EventController {

    private final EventMapper eventMapper;
    private final CacheService cacheService;

    public EventController(EventMapper eventMapper, CacheService cacheService) {
        this.eventMapper = eventMapper;
        this.cacheService = cacheService;
    }

    /** GET /api/Wuhan_events/  可选过滤 ?name=&level=&car_num=&phone=&event_num=&area= */
    @GetMapping({"/api/Wuhan_events", "/api/Wuhan_events/"})
    public ApiResponse list(@RequestParam(value = "name", required = false) String name,
                            @RequestParam(value = "level", required = false) Integer level,
                            @RequestParam(value = "car_num", required = false) String carNum,
                            @RequestParam(value = "phone", required = false) String phone,
                            @RequestParam(value = "event_num", required = false) String eventNum,
                            @RequestParam(value = "area", required = false) String area) {
        String cacheKey = CacheKeys.eventsList(name, level, carNum, phone, eventNum, area);
        Object value = cacheService.getOrLoad(cacheKey, () -> {
            List<Event> records = eventMapper.select(null, name, level, carNum, phone, eventNum, area);
            return records.isEmpty() ? CacheService.EMPTY : toFeatureCollection(records);
        });
        if (value == CacheService.EMPTY) {
            return ApiResponse.ok(toFeatureCollection(List.of()));
        }
        return ApiResponse.ok(value);
    }

    /** GET /api/Wuhan_events/{id} */
    @GetMapping("/api/Wuhan_events/{id}")
    public ApiResponse detail(@PathVariable String id) {
        String cacheKey = CacheKeys.eventDetail(id);
        Object value = cacheService.getOrLoad(cacheKey, () -> {
            List<Event> records = eventMapper.select(id, null, null, null, null, null, null);
            return records.isEmpty() ? CacheService.EMPTY : toFeatureCollection(records);
        });
        if (value == CacheService.EMPTY) {
            return ApiResponse.ok(toFeatureCollection(List.of()));
        }
        return ApiResponse.ok(value);
    }

    /** GET /api/Wuhan_events/{id}/buffer?distance=1000  缓冲区分析 */
    @GetMapping("/api/Wuhan_events/{id}/buffer")
    public ApiResponse buffer(@PathVariable String id,
                              @RequestParam(value = "distance", defaultValue = "1000") int distance) {
        if (distance < 1 || distance > 50000) {
            throw new BadRequestException("distance 需在 1~50000 之间");
        }

        String cacheKey = CacheKeys.eventBuffer(id, distance);
        Object value = cacheService.getOrLoad(cacheKey, () -> {
            List<Event> targetList = eventMapper.select(id, null, null, null, null, null, null);
            if (targetList.isEmpty()) {
                return CacheService.EMPTY;
            }
            Event target = targetList.get(0);
            String bufferGeoJson = eventMapper.selectBufferGeoJson(id, distance);
            List<Event> within = eventMapper.selectWithinBuffer(id, distance);

            Map<String, Object> bufferProperties = new LinkedHashMap<>();
            bufferProperties.put("id", target.getId());
            bufferProperties.put("name", target.getName());
            bufferProperties.put("level", target.getLevel());
            bufferProperties.put("distance", distance);

            Map<String, Object> result = new LinkedHashMap<>();
            result.put("buffer", GeoJsonUtil.feature(bufferProperties,
                    GeoJsonUtil.readGeometry(bufferGeoJson)));
            result.put("events", toFeatureCollection(within));
            result.put("count", within.size());
            return result;
        });
        if (value == CacheService.EMPTY) {
            throw new NotFoundException("事故点 " + id + " 不存在");
        }
        return ApiResponse.ok(value);
    }

    /** POST /api/Wuhan_events/ */
    @PostMapping({"/api/Wuhan_events", "/api/Wuhan_events/"})
    public ApiResponse create(@RequestBody EventRequest request) {
        if (request.getName() == null || request.getLevel() == null
                || request.getCarNum() == null || request.getPhone() == null
                || request.getEventNum() == null || request.getArea() == null
                || request.getGeom() == null) {
            throw new BadRequestException("name、level、car_num、phone、event_num、area、geom 为必填项");
        }
        if (request.getLevel() < 0 || request.getLevel() > 5) {
            throw new BadRequestException("level 需在 0~5 之间");
        }

        String id = UUID.randomUUID().toString();
        eventMapper.insert(id, request.getName(), request.getLevel(), request.getCarNum(),
                request.getPhone(), request.getEventNum(), request.getArea(),
                GeoJsonUtil.write(request.getGeom()));
        evictCache();

        Event saved = eventMapper.select(id, null, null, null, null, null, null).get(0);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("id", saved.getId());
        data.put("geojson", saved.getGeojson());
        data.put("name", saved.getName());
        data.put("level", saved.getLevel());
        data.put("car_num", saved.getCarNum());
        data.put("phone", saved.getPhone());
        data.put("event_num", saved.getEventNum());
        data.put("area", saved.getArea());
        return ApiResponse.ok(data);
    }

    /** DELETE /api/Wuhan_events/{id} */
    @DeleteMapping("/api/Wuhan_events/{id}")
    public ApiResponse delete(@PathVariable String id) {
        if (eventMapper.deleteById(id) == 0) {
            throw new NotFoundException("id not found");
        }
        evictCache();
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("deleted", id);
        return ApiResponse.ok(data);
    }

    /** 写操作后清理事件列表/详情/缓冲区及空间查询缓存 */
    private void evictCache() {
        cacheService.evict(CacheKeys.EVENTS_PATTERN, CacheKeys.SPATIAL_PATTERN);
    }

    private Map<String, Object> toFeatureCollection(List<Event> records) {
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
            features.add(GeoJsonUtil.feature(properties, GeoJsonUtil.readGeometry(record.getGeojson())));
        }
        return GeoJsonUtil.featureCollection(features);
    }
}
