package com.wuhan.smartcity.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.JsonNode;

/** POST /api/Wuhan_events/ 请求体，字段名与 Python Wuhan_eventsInSchema 一致 */
public class EventRequest {

    private String name;

    private Integer level;

    @JsonProperty("car_num")
    private String carNum;

    private String phone;

    @JsonProperty("event_num")
    private String eventNum;

    private String area;

    /** 可选：初始处置状态（reported / processing / closed），不传由后端默认 reported */
    private String status;

    /** GeoJSON 几何对象，例如 {"type":"Point","coordinates":[lng,lat]} */
    private JsonNode geom;

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public Integer getLevel() {
        return level;
    }

    public void setLevel(Integer level) {
        this.level = level;
    }

    public String getCarNum() {
        return carNum;
    }

    public void setCarNum(String carNum) {
        this.carNum = carNum;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public String getEventNum() {
        return eventNum;
    }

    public void setEventNum(String eventNum) {
        this.eventNum = eventNum;
    }

    public String getArea() {
        return area;
    }

    public void setArea(String area) {
        this.area = area;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public JsonNode getGeom() {
        return geom;
    }

    public void setGeom(JsonNode geom) {
        this.geom = geom;
    }
    
}
