package com.wuhan.smartcity.mapper;

import com.wuhan.smartcity.entity.RouteResult;
import org.apache.ibatis.annotations.Param;

/** 路径规划 Mapper（pgRouting），SQL 见 resources/mapper/RouteMapper.xml */
public interface RouteMapper {

    /** 事故点 → 指定 POI 的最快路径（Dijkstra，时间成本，无向图） */
    RouteResult routeEventToPoi(@Param("eventId") String eventId, @Param("poiId") Integer poiId);
}
