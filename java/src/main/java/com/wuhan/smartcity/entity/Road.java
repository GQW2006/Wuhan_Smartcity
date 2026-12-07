package com.wuhan.smartcity.entity;

import lombok.Data;

/** 对应表 "Wuhan_roads"：id / geom(LineString,4326) / name / osm_id / type */
@Data
public class Road {

    private Integer id;
    private String name;
    /** 对应列 osm_id */
    private Long osmId;
    private String type;
    /** ST_AsGeoJSON(geom) 的结果 */
    private String geojson;
}
