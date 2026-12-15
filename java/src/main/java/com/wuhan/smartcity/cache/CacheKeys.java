package com.wuhan.smartcity.cache;

/**
 * 缓存 key 统一管理：命名规则固定，便于查询与按前缀清理。
 */
public final class CacheKeys {

    private static final String PREFIX = "wuhan";

    /** 建筑相关缓存（列表/详情） */
    public static final String BUILDINGS_PATTERN = PREFIX + ":buildings:*";
    /** 道路相关缓存（列表/详情） */
    public static final String ROADS_PATTERN = PREFIX + ":roads:*";
    /** 事件相关缓存（列表/详情/缓冲区） */
    public static final String EVENTS_PATTERN = PREFIX + ":events:*";
    /** 空间 bbox 查询缓存（三个图层共用） */
    public static final String SPATIAL_PATTERN = PREFIX + ":spatial:*";
    /** 医院相关缓存（列表/详情） */
    public static final String HOSPITAL_PATTERN = PREFIX + ":hospitalpoi:*";
    
    private CacheKeys() {
    }

    public static String buildingsList(Integer elevation) {
        return PREFIX + ":buildings:list:elevation=" + value(elevation);
    }

    public static String buildingDetail(Integer id) {
        return PREFIX + ":buildings:detail:" + id;
    }

    public static String roadsList(String type, String name) {
        return PREFIX + ":roads:list:type=" + value(type) + ":name=" + value(name);
    }

    public static String roadDetail(Integer id) {
        return PREFIX + ":roads:detail:" + id;
    }

    public static String eventsList(String name, Integer level, String carNum,
                                    String phone, String eventNum, String area,
                                    String status, String startTime, String endTime) {
    return PREFIX + ":events:list:name=" + value(name)
                + ":level=" + value(level)
                + ":carNum=" + value(carNum)
                + ":phone=" + value(phone)
                + ":eventNum=" + value(eventNum)
                + ":area=" + value(area)
                + ":status=" + value(status)
                + ":start=" + value(startTime)
                + ":end=" + value(endTime);
    }


    public static String eventDetail(String id) {
        return PREFIX + ":events:detail:" + id;
    }

    public static String eventBuffer(String id, int distance) {
        return PREFIX + ":events:buffer:" + id + ":" + distance;
    }

    /** 事故点最近设施缓存（挂在 events 域下，事件删除时随 EVENTS_PATTERN 一起失效） */
    public static String eventNearest(String id, String type, int k) {
        return PREFIX + ":events:nearest:" + id + ":" + value(type) + ":" + k;
    }

    /** 事故黑点聚类缓存（挂 events 域下，事件增删/状态流转时随 EVENTS_PATTERN 自动失效） */
    public static String eventClusters(int eps, int minPoints) {
        return PREFIX + ":events:clusters:" + eps + ":" + minPoints;
    }

    /** 路径规划缓存（挂 events 域下，事件变更时随 EVENTS_PATTERN 自动失效） */
    public static String eventRoute(String eventId, Integer poiId) {
        return PREFIX + ":events:route:" + eventId + ":" + poiId;
    }


    public static String bbox(String layer, double minx, double miny, double maxx, double maxy, int limit) {
        return PREFIX + ":spatial:bbox:" + layer
                + ":" + minx + "," + miny + "," + maxx + "," + maxy
                + ":limit=" + limit;
    }

    public static String hospitalList(String type, String name, String grade, String area) {
        return PREFIX + ":hospitalpoi:list:type=" + value(type)
         + ":name=" + value(name)
        +"grade=" + value(grade)+
        ":area=" + value(area);
    }

    public static String hospitalDetail(Integer id) {
        return PREFIX + ":hospitalpoi:detail:" + id;
       }

    private static String value(Object value) {
        return value == null ? "all" : String.valueOf(value);
    }
}
