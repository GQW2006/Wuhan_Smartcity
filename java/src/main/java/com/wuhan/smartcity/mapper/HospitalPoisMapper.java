package com.wuhan.smartcity.mapper;

import com.wuhan.smartcity.entity.HospitalPois;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface HospitalPoisMapper {
     List<HospitalPois> select(@Param("id") Integer id,
                     @Param("type") String type,
                     @Param("name") String name,
                     @Param("grade") String grade,
                     @Param("area") String area);

    int maxId();

    int insert(@Param("id") Integer id,
               @Param("name") String name,
               @Param("type") String type,
               @Param("grade") String grade,
               @Param("area") String area,
               @Param("geojson") String geojson);

    int deleteById(@Param("id") Integer id);

    List<HospitalPois> selectByBbox(@Param("minx") double minx,
                           @Param("miny") double miny,
                           @Param("maxx") double maxx,
                           @Param("maxy") double maxy,
                           @Param("limit") int limit);
     
     /** 查询距指定事故点最近的 k 个设施，按 KNN（<-> 运算符，走 GiST 索引）排序 */
     List<HospitalPois> selectNearest(@Param("eventId") String eventId,
                            @Param("type") String type,
                            @Param("k") int k);

}
