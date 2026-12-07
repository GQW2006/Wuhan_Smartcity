package com.wuhan.smartcity.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.JsonNode;

/** POST /api/Wuhan_roads/ 请求体，字段名与 Python Wuhan_roadsInSchema 一致 */
public class RoadRequest {

    private String name;

    @JsonProperty("osm_id")
    private Long osmId;

    private String type;

    /** GeoJSON 几何对象，例如 {"type":"LineString","coordinates":[...]} */
    private JsonNode geom;

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public Long getOsmId() {
        return osmId;
    }

    public void setOsmId(Long osmId) {
        this.osmId = osmId;
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public JsonNode getGeom() {
        return geom;
    }

    public void setGeom(JsonNode geom) {
        this.geom = geom;
    }
}
