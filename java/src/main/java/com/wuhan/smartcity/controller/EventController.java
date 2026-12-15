package com.wuhan.smartcity.controller;

import com.wuhan.smartcity.cache.CacheKeys;
import com.wuhan.smartcity.cache.CacheService;
import com.wuhan.smartcity.common.ApiResponse;
import com.wuhan.smartcity.common.BadRequestException;
import com.wuhan.smartcity.common.GeoJsonUtil;
import com.wuhan.smartcity.common.NotFoundException;
import com.wuhan.smartcity.dto.EventRequest;
import com.wuhan.smartcity.dto.EventStatusRequest;
import com.wuhan.smartcity.entity.Event;
import com.wuhan.smartcity.entity.HospitalPois;
import com.wuhan.smartcity.entity.RouteResult;
import com.wuhan.smartcity.mapper.EventMapper;
import com.wuhan.smartcity.mapper.HospitalPoisMapper;
import com.wuhan.smartcity.mapper.RouteMapper;
import com.wuhan.smartcity.entity.EventCluster;

import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;


import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** 交通事件接口：/api/Wuhan_events */
@RestController
public class EventController {

    private final EventMapper eventMapper;
    private final CacheService cacheService;
    private final HospitalPoisMapper hospitalPoisMapper;
    private final RouteMapper routeMapper;

    public EventController(EventMapper eventMapper, CacheService cacheService, HospitalPoisMapper hospitalPoisMapper, RouteMapper routeMapper) {
        this.eventMapper = eventMapper;
        this.cacheService = cacheService;
        this.hospitalPoisMapper = hospitalPoisMapper;
        this.routeMapper = routeMapper;
    }

    /** GET /api/Wuhan_events/  可选过滤 ?name=&level=&car_num=&phone=&event_num=&area= */
    @GetMapping({"/api/Wuhan_events", "/api/Wuhan_events/"})
    public ApiResponse list(@RequestParam(value = "name", required = false) String name,
                            @RequestParam(value = "level", required = false) Integer level,
                            @RequestParam(value = "car_num", required = false) String carNum,
                            @RequestParam(value = "phone", required = false) String phone,
                            @RequestParam(value = "event_num", required = false) String eventNum,
                            @RequestParam(value = "area", required = false) String area,
                            @RequestParam(value = "status", required = false) String status,
                            @RequestParam(value = "start_time", required = false) String startTime,
                            @RequestParam(value = "end_time", required = false) String endTime) {
        String cacheKey = CacheKeys.eventsList(name, level, carNum, phone, eventNum, area, status, startTime, endTime);
        Object value = cacheService.getOrLoad(cacheKey, () -> {
            List<Event> records = eventMapper.select(null, name, level, carNum, phone, eventNum, area, status, startTime, endTime);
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
            List<Event> records = eventMapper.select(id, null, null, null, null, null, null, null, null, null);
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
            List<Event> targetList = eventMapper.select(id, null, null, null, null, null, null, null, null, null);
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

    /** GET /api/Wuhan_events/{id}/nearest?type=hospital&k=3  最近设施查询（应急救援调度） */
    @GetMapping("/api/Wuhan_events/{id}/nearest")
    public ApiResponse nearest(@PathVariable String id,
                               @RequestParam(value = "type", defaultValue = "hospital") String type,
                               @RequestParam(value = "k", defaultValue = "3") int k) {
        if (k < 1 || k > 20) {
            throw new BadRequestException("k 需在 1~20 之间");
        }

        String cacheKey = CacheKeys.eventNearest(id, type, k);
        Object value = cacheService.getOrLoad(cacheKey, () -> {
            // 先确认事故点存在（和 buffer 一样，不存在要 404 而不是返回空列表）
            List<Event> targetList = eventMapper.select(id, null, null, null, null, null, null, null, null, null);
            if (targetList.isEmpty()) {
                return CacheService.EMPTY;
            }
        Event target = targetList.get(0);

        List<HospitalPois> facilities = hospitalPoisMapper.selectNearest(id, type, k);

        List<Map<String, Object>> features = new ArrayList<>(facilities.size());
        for (HospitalPois poi : facilities) {
            Map<String, Object> properties = new LinkedHashMap<>();
            properties.put("id", poi.getId());
            properties.put("name", poi.getName());
            properties.put("type", poi.getType());
            properties.put("grade", poi.getGrade());
            properties.put("area", poi.getArea());
            properties.put("distance", poi.getDistance());   // 直线距离，单位米
            features.add(GeoJsonUtil.feature(properties, GeoJsonUtil.readGeometry(poi.getGeojson())));
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("event_id", target.getId());
        result.put("event_name", target.getName());
        result.put("facilities", GeoJsonUtil.featureCollection(features));
        result.put("count", features.size());
        return result;
    });
        if (value == CacheService.EMPTY) {
            throw new NotFoundException("事故点 " + id + " 不存在");
        }
        return ApiResponse.ok(value);
    }

    /** GET /api/Wuhan_events/clusters?eps=500&min_points=3  DBSCAN 事故黑点聚类 */
    @GetMapping("/api/Wuhan_events/clusters")
    public ApiResponse clusters(@RequestParam(value = "eps", defaultValue = "1000") int eps,
                               @RequestParam(value = "min_points", defaultValue = "3") int minPoints) {                   
        if (eps < 50 || eps > 50000 || minPoints < 2 || minPoints > 20) {
            throw new BadRequestException("eps 需在 50~50000，min_points 需在 2~20 之间");
        }

        String cacheKey = CacheKeys.eventClusters(eps, minPoints);
        Object value = cacheService.getOrLoad(cacheKey, () -> {
            List<EventCluster> clusters = eventMapper.selectClusters(eps, minPoints);
            if (clusters.isEmpty()) {
                return CacheService.EMPTY;
            }

       List<Map<String, Object>> features = new ArrayList<>(clusters.size());
        for (EventCluster c : clusters) {
            Map<String, Object> properties = new LinkedHashMap<>();
            properties.put("cluster_id", c.getClusterId());
            properties.put("count", c.getCount());
            properties.put("avg_level", c.getAvgLevel());
            features.add(GeoJsonUtil.feature(properties, GeoJsonUtil.readGeometry(c.getGeojson())));
        }
        return GeoJsonUtil.featureCollection(features);
    });
    if (value == CacheService.EMPTY) {
        return ApiResponse.ok(GeoJsonUtil.featureCollection(List.of()));
    }
        return ApiResponse.ok(value);
}

/** GET /api/Wuhan_events/{id}/route?poi_id=123  事故点 → 指定医院的最快路径 */
@GetMapping("/api/Wuhan_events/{id}/route")
public ApiResponse route(@PathVariable String id,
                         @RequestParam(value = "poi_id") Integer poiId) {
    if (eventMapper.select(id, null, null, null, null, null, null, null, null, null).isEmpty()) {
        throw new NotFoundException("事故点 " + id + " 不存在");
    }
    if (hospitalPoisMapper.select(poiId, null, null, null, null).isEmpty()) {
        throw new NotFoundException("POI " + poiId + " 不存在");
    }

    String cacheKey = CacheKeys.eventRoute(id, poiId);
    Object value = cacheService.getOrLoad(cacheKey, () -> {
        RouteResult route = routeMapper.routeEventToPoi(id, poiId);
        if (route == null || route.getGeojson() == null) {
            return CacheService.EMPTY;   // 路网不连通：两点之间没有路径
        }
        Map<String, Object> properties = new LinkedHashMap<>();
        properties.put("event_id", id);
        properties.put("poi_id", poiId);
        properties.put("distance_m", route.getDistanceM());
        properties.put("duration_s", route.getDurationS());

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("distance_m", route.getDistanceM());
        result.put("duration_s", route.getDurationS());
        result.put("route", GeoJsonUtil.feature(properties, GeoJsonUtil.readGeometry(route.getGeojson())));
        return result;
    });
    if (value == CacheService.EMPTY) {
        throw new BadRequestException("两点之间路网不连通，无法规划路径");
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
        // status 可选：传了必须合法，没传默认 reported（已上报）
        String status = request.getStatus();
        if (status == null) {
            status = "reported";
        } else if (!STATUS_TRANSITIONS.containsKey(status)) {
            throw new BadRequestException("status 仅支持 reported / processing / closed");
        }

        String id = UUID.randomUUID().toString();
        eventMapper.insert(id, request.getName(), request.getLevel(), request.getCarNum(),
                request.getPhone(), request.getEventNum(), request.getArea(),
                status, GeoJsonUtil.write(request.getGeom()));
        evictCache();

        Event saved = eventMapper.select(id, null, null, null, null, null, null, null, null, null).get(0);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("id", saved.getId());
        data.put("geojson", saved.getGeojson());
        data.put("name", saved.getName());
        data.put("level", saved.getLevel());
        data.put("car_num", saved.getCarNum());
        data.put("phone", saved.getPhone());
        data.put("event_num", saved.getEventNum());
        data.put("area", saved.getArea());
        data.put("status", saved.getStatus());
        data.put("occurred_at", saved.getOccurredAT());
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

        /** 状态机：reported → processing → closed，closed 为终态不允许回退 */
    private static final Map<String, Set<String>> STATUS_TRANSITIONS = Map.of(
            "reported", Set.of("processing"),
            "processing", Set.of("closed"),
            "closed", Set.of());

    /** PUT /api/Wuhan_events/{id}/status  body: {"status":"processing"} */
    @PutMapping("/api/Wuhan_events/{id}/status")
    public ApiResponse updateStatus(@PathVariable String id,
                                    @RequestBody EventStatusRequest request) {
        String target = request.getStatus();
        if (target == null || !STATUS_TRANSITIONS.containsKey(target)) {
            throw new BadRequestException("status 仅支持 reported / processing / closed");
        }

        // 查当前状态：直接查库不走缓存，状态判断必须拿到最新值
        List<Event> current = eventMapper.select(id, null, null, null, null, null, null, null, null, null);
        if (current.isEmpty()) {
            throw new NotFoundException("id not found");
        }
        String from = current.get(0).getStatus();

        if (!STATUS_TRANSITIONS.get(from).contains(target)) {
            throw new BadRequestException("不支持从 " + from + " 流转到 " + target);
        }

        eventMapper.updateStatus(id, target);
        evictCache();   // EVENTS_PATTERN 已覆盖列表/详情/缓冲区，无需新增

        Event saved = eventMapper.select(id, null, null, null, null, null, null, null, null, null).get(0);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("id", saved.getId());
        data.put("status", saved.getStatus());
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
            properties.put("status", record.getStatus());
            properties.put("occurred_at", record.getOccurredAT());
            features.add(GeoJsonUtil.feature(properties, GeoJsonUtil.readGeometry(record.getGeojson())));
        }
        return GeoJsonUtil.featureCollection(features);
    }
}
