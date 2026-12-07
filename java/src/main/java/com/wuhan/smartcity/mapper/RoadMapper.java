package com.wuhan.smartcity.mapper;

import com.wuhan.smartcity.entity.Road;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/** 道路表 Mapper，SQL 见 resources/mapper/RoadMapper.xml */
public interface RoadMapper {

    List<Road> select(@Param("id") Integer id,
                      @Param("type") String type,
                      @Param("name") String name);

    int maxId();

    int insert(@Param("id") Integer id,
               @Param("name") String name,
               @Param("osmId") Long osmId,
               @Param("type") String type,
               @Param("geojson") String geojson);

    int deleteById(@Param("id") Integer id);

    List<Road> selectByBbox(@Param("minx") double minx,
                            @Param("miny") double miny,
                            @Param("maxx") double maxx,
                            @Param("maxy") double maxy,
                            @Param("limit") int limit);
}
