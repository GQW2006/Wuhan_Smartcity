package com.wuhan.smartcity.mapper;

import com.wuhan.smartcity.entity.Building;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 建筑表 Mapper，SQL 见 resources/mapper/BuildingMapper.xml。
 * 表名/列名是 PostgreSQL 中的大小写敏感标识符（Wuhan_Buildings / Elevation），XML 中用双引号引用。
 */
public interface BuildingMapper {

    List<Building> select(@Param("id") Integer id, @Param("elevation") Integer elevation);

    int maxId();

    int insert(@Param("id") Integer id,
               @Param("elevation") Integer elevation,
               @Param("geojson") String geojson);

    int deleteById(@Param("id") Integer id);

    List<Building> selectByBbox(@Param("minx") double minx,
                                @Param("miny") double miny,
                                @Param("maxx") double maxx,
                                @Param("maxy") double maxy,
                                @Param("limit") int limit);
}
