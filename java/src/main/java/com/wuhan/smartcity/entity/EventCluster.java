package com.wuhan.smartcity.entity;

import lombok.Data;

/** 事故黑点聚类结果（DBSCAN）：一个聚类 = 一个事故高发点 */
@Data
public class EventCluster {

    /** 聚类编号 */
    private Integer clusterId;
    /** 聚类内事故数量 */
    private Integer count;
    /** 平均事故等级 */
    private Double avgLevel;
    /** 聚类中心点 GeoJSON */
    private String geojson;
}

