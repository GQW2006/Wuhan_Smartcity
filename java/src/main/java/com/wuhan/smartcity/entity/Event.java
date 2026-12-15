package com.wuhan.smartcity.entity;

import lombok.Data;

/** 对应表 "Wuhan_events"：id(String) / geom(Point,4326) / name / level / car_num / phone / event_num / area */
@Data
public class Event {

    private String id;
    private String name;
    private Integer level;
    /** 对应列 car_num */
    private String carNum;
    private String phone;
    /** 对应列 event_num */
    private String eventNum;
    private String area;
    /** ST_AsGeoJSON(geom) 的结果 */
    private String geojson;
    private String status;
    private String occurredAT;
}
