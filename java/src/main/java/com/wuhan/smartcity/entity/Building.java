package com.wuhan.smartcity.entity;

import lombok.Data;

/** 对应表 "Wuhan_Buildings"：id / geom(Polygon,4326) / Elevation */
@Data
public class Building {

    private Integer id;
    /** 对应列 "Elevation" */
    private Integer elevation;
    /** ST_AsGeoJSON(geom) 的结果 */
    private String geojson;
}
