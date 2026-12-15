// 导入request实例
import request from './request'

// 编写接口

// 获取城市建筑数据
export const getCityBuildings = () => {
  return request({
    url: '/api/Wuhan_Buildings/',
    method: 'GET',
  })
}

// 获取道路数据
export const getRoads = () => {
  return request({
    url: '/api/Wuhan_roads/',
    method: 'GET',
  })
}

// 获取交通事件数据
export const getEvents = () => {
  return request({
    url: '/api/Wuhan_events/',
    method: 'GET',
  })
}

// 获取事故点缓冲区分析结果（后端 ST_Buffer 计算，distance 为半径米）
export const getEventBuffer = (id, distance = 1000) => {
  return request({
    url: `/api/Wuhan_events/${id}/buffer`,
    method: 'GET',
    params: { distance },
  })
}

// bbox 空间查询（后端 PostGIS ST_MakeEnvelope + ST_Intersects，返回 GeoJSON）
export const getSpatialByBbox = ({ layer = 'events', bbox, limit = 1000 }) => {
  const [minx, miny, maxx, maxy] = bbox
  return request({
    url: '/api/spatial/bbox',
    method: 'GET',
    params: { layer, minx, miny, maxx, maxy, limit },
  })
}

// 获取医院 POI 数据（可选筛选 type/grade/area/name）
export const getPois = (params = {}) => {
  return request({
    url: '/api/Wuhan_hospitalpois/',
    method: 'GET',
    params, // { type: 'hospital', grade: '三级甲等', area: '洪山区', name: '协和' }
  })
}

// 事件状态流转：reported → processing → closed
export const updateEventStatus = (id, status) => {
  return request({
    url: `/api/Wuhan_events/${id}/status`,
    method: 'PUT',
    data: { status },
  })
}

// 新增事故（geom 由地图选点得到）
export const createEvent = (data) => {
  return request({
    url: '/api/Wuhan_events/',
    method: 'POST',
    data,
  })
}

// 查询事故点最近的 k 个设施（默认 3 家医院）
export const getNearestFacilities = (eventId, params = {}) => {
  return request({
    url: `/api/Wuhan_events/${eventId}/nearest`,
    method: 'GET',
    params, // { type: 'hospital', k: 3 }
  })
}

// 事故黑点聚类（DBSCAN，eps 邻域半径单位米）
export const getEventClusters = (params = {}) => {
  return request({
    url: '/api/Wuhan_events/clusters',
    method: 'GET',
    params, // { eps: 500, min_points: 3 }
  })
}

// 事故点 → 指定医院的最快路径（pgRouting Dijkstra，时间成本）
export const getRoute = (eventId, poiId) => {
  return request({
    url: `/api/Wuhan_events/${eventId}/route`,
    method: 'GET',
    params: { poi_id: poiId },
  })
}


