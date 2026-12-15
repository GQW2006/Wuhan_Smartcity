package com.wuhan.smartcity.dto;

import com.fasterxml.jackson.databind.JsonNode;



public class HospitalPoisRequest {
    private String name;
    private String type;
    private String grade;
    private String area;
    private JsonNode geom;  

    public JsonNode getGeom() {
        return geom;
    }
    public void setGeom(JsonNode geom) {
        this.geom = geom;
    }
    public String getName() {
        return name;
    }
    public void setName(String name) {
        this.name = name;
    }
    public String getType() {
        return type;
    }
    public void setType(String type) {
        this.type = type;
    }
    public String getGrade() {
        return grade;
    }
    public void setGrade(String grade) {
        this.grade = grade;
    }
    public String getArea() {
        return area;
    }
    public void setArea(String area) {
        this.area = area;
    }
   
}
