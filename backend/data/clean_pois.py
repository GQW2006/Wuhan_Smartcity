# -*- coding: utf-8 -*-
"""
OSM POI GeoJSON 清洗脚本：
输入 Overpass Turbo / QGIS 导出的原始 GeoJSON（大量稀疏 tag 字段），
输出只保留 name/type/grade + Point 几何的干净 GeoJSON，供导入 PostGIS。

用法:
    python clean_pois.py <输入.geojson> <输出.geojson>

清洗规则:
    1. amenity 映射为 type: hospital/clinic/doctors -> 对应中文类目不变，原值保留
    2. name 取值优先级: name:zh -> name -> alt_name:zh -> alt_name；无名记录丢弃
    3. Polygon/MultiPolygon 取质心转 Point（ST_GeomFromGeoJSON 入库要求 Point）
    4. 坐标落在武汉范围外(113.6~115.2, 29.9~31.5)的记录丢弃（防止区域查询误抓）
    5. 按 (name, 坐标四舍五入到小数点后5位) 去重
"""
import json
import sys

WUHAN_BBOX = (113.6, 29.9, 115.2, 31.5)  # minx, miny, maxx, maxy
ALLOWED_TYPES = {"hospital", "clinic", "doctors", "school", "fire_station", "university"}


def pick_name(tags):
    for key in ("name:zh", "name", "alt_name:zh", "alt_name", "name:en"):
        value = tags.get(key)
        if value and value.strip():
            return value.strip()
    return None


def centroid(coords):
    """简单质心：Polygon 外环顶点平均值（演示级精度足够）"""
    ring = coords[0] if isinstance(coords[0][0], (list, tuple)) else coords
    xs = [p[0] for p in ring]
    ys = [p[1] for p in ring]
    return [sum(xs) / len(xs), sum(ys) / len(ys)]


def to_point(geometry):
    if geometry is None:
        return None
    gtype = geometry.get("type")
    if gtype == "Point":
        return geometry["coordinates"]
    if gtype == "Polygon":
        return centroid(geometry["coordinates"])
    if gtype == "MultiPolygon":
        return centroid(geometry["coordinates"][0])
    return None


def in_wuhan(lon, lat):
    minx, miny, maxx, maxy = WUHAN_BBOX
    return minx <= lon <= maxx and miny <= lat <= maxy


def main(src_path, dst_path):
    with open(src_path, encoding="utf-8") as f:
        raw = json.load(f)

    seen = set()
    features = []
    dropped = {"no_name": 0, "bad_type": 0, "bad_geom": 0, "out_of_wuhan": 0, "dup": 0}

    for feat in raw.get("features", []):
        tags = feat.get("properties") or {}
        poi_type = tags.get("amenity")
        if poi_type not in ALLOWED_TYPES:
            dropped["bad_type"] += 1
            continue

        name = pick_name(tags)
        if not name:
            dropped["no_name"] += 1
            continue

        point = to_point(feat.get("geometry"))
        if not point:
            dropped["bad_geom"] += 1
            continue
        lon, lat = point[0], point[1]
        if not in_wuhan(lon, lat):
            dropped["out_of_wuhan"] += 1
            continue

        dedup_key = (name, round(lon, 5), round(lat, 5))
        if dedup_key in seen:
            dropped["dup"] += 1
            continue
        seen.add(dedup_key)

        features.append({
            "type": "Feature",
            "properties": {
                "name": name,
                "type": poi_type,
                "grade": tags.get("grade"),  # OSM 一般没有，预留给三甲名单补充
            },
            "geometry": {"type": "Point", "coordinates": [lon, lat]},
        })

    out = {"type": "FeatureCollection", "features": features}
    with open(dst_path, "w", encoding="utf-8") as f:
        json.dump(out, f, ensure_ascii=False, indent=1)

    print(f"输入 {len(raw.get('features', []))} 条 -> 输出 {len(features)} 条")
    print(f"丢弃明细: {dropped}")


if __name__ == "__main__":
    if len(sys.argv) != 3:
        print(__doc__)
        sys.exit(1)
    main(sys.argv[1], sys.argv[2])
