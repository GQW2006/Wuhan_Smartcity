package com.wuhan.smartcity.mapper;

import com.wuhan.smartcity.entity.Event;
import com.wuhan.smartcity.entity.EventCluster;

import org.apache.ibatis.annotations.Param;

import java.util.List;

/** 交通事件表 Mapper（id 为 String UUID），SQL 见 resources/mapper/EventMapper.xml */
public interface EventMapper {

    List<Event> select(@Param("id") String id,
                       @Param("name") String name,
                       @Param("level") Integer level,
                       @Param("carNum") String carNum,
                       @Param("phone") String phone,
                       @Param("eventNum") String eventNum,
                       @Param("area") String area,
                       @Param("status") String status,
                       @Param("startTime") String startTime,
                       @Param("endTime") String endTime);

    int insert(@Param("id") String id,
               @Param("name") String name,
               @Param("level") Integer level,
               @Param("carNum") String carNum,
               @Param("phone") String phone,
               @Param("eventNum") String eventNum,
               @Param("area") String area,
               @Param("status") String status,
               @Param("geojson") String geojson);

    int deleteById(@Param("id") String id);

    /** 更新事件状态 */
    int updateStatus(@Param("id") String id, @Param("status") String status);

    /** 缓冲区面 GeoJSON：按米计算（geography），再转回 4326 输出 */
    String selectBufferGeoJson(@Param("id") String id, @Param("distance") int distance);

    /** 缓冲区内其他事故点（排除自身，按距离由近到远） */
    List<Event> selectWithinBuffer(@Param("id") String id, @Param("distance") int distance);

    List<Event> selectByBbox(@Param("minx") double minx,
                             @Param("miny") double miny,
                             @Param("maxx") double maxx,
                             @Param("maxy") double maxy,
                             @Param("limit") int limit);

    /** DBSCAN 事故黑点聚类：eps 邻域半径（米），minPoints 核心点最小邻居数 */
    List<EventCluster> selectClusters(@Param("eps") int eps, @Param("minPoints") int minPoints);

}
