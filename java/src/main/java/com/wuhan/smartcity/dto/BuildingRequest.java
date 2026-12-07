package com.wuhan.smartcity.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.JsonNode;

/** POST /api/Wuhan_Buildings/ 请求体，字段名与 Python Wuhan_BuildingsInSchema 一致 */
public class BuildingRequest {

    @JsonProperty("Elevation")
    private Integer elevation;

    /** GeoJSON 几何对象，例如 {"type":"Polygon","coordinates":[...]} */
    private JsonNode geom;

    public Integer getElevation() {
        return elevation;
    }

    public void setElevation(Integer elevation) {
        this.elevation = elevation;
    }

    public JsonNode getGeom() {
        return geom;
    }

    public void setGeom(JsonNode geom) {
        this.geom = geom;
    }
}
