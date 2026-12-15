package com.wuhan.smartcity.entity;

import lombok.Data;

/** 路径规划结果：合并后的路径线 + 里程 + 预计耗时 */
@Data
public class RouteResult {

    /** 总里程（米） */
    private Double distanceM;
    /** 预计行驶时间（秒），按道路类型车速估算 */
    private Double durationS;
    /** 路径 LineString 的 GeoJSON */
    private String geojson;
}
