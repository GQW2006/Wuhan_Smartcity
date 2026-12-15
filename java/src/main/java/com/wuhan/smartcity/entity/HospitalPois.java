package com.wuhan.smartcity.entity;
import lombok.Data;
/** 对应表 "Wuhan_hospitalpois"：id / geom(Point,4326) / amenity / name_clean / grade / area */
@Data
public class HospitalPois {
    private Integer id;
    private String type;
    private  String name;
    private  String grade;
    private  String area;
    // ST_AsGeoJSON(geom) 的结果
    private  String geojson;
    /** 直线距离（米），仅 nearest 查询时填充 */
    private  Double distance;

}
