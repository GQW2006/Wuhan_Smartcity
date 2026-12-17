# 武汉智慧城市（Wuhan Smart City）

> 基于 **Vue 3 + Vite + Mapbox GL + AntV L7 / G2** 前端，以及 **Spring Boot + MyBatis**（主）/ **Flask**（备）两套共用同一 PostgreSQL 数据库的后端，构建的武汉智慧城市三维可视化大屏。
> 前端通过 GeoJSON 接口渲染武汉建筑、道路、交通事件与医院 POI，配套图表统计面板与地图交互工具；
> 后端基于 PostGIS 提供空间查询（bbox、缓冲区、KNN 最近设施、DBSCAN 聚类），并基于 pgRouting 提供路网最短路径规划。

## 📸 界面预览

<table>
  <tr>
    <td width="50%"><img src="docs/images/globe.png" alt="3D 地球视角" /><br /><sub>3D 地球视角：globe 投影 + 大气层，地球 / 城市双视角自由切换</sub></td>
    <td width="50%"><img src="docs/images/main-city.png" alt="城市三维视角" /><br /><sub>城市视角：建筑按高度拉伸 + 道路流线动画 + 医院 POI + 双侧统计图表</sub></td>
  </tr>
  <tr>
    <td width="50%"><img src="docs/images/nearest-hospital.png" alt="最近医院调度" /><br /><sub>事故查询：框选后端空间查询 + 结果表格 + 最近 3 家医院调度</sub></td>
    <td width="50%"><img src="docs/images/route-planning.png" alt="路径规划" /><br /><sub>路径规划：事故点 → 医院最快路径（pgRouting 最短路，青色路线）</sub></td>
  </tr>
</table>

> 缓冲区分析、事故黑点聚类、热力分析、事故上报与状态流转等功能可本地启动后交互查看，启动方式见下方「快速开始」。

## ✨ 功能特性

## ✨ 功能特性

- **3D 地球 / 城市双视角**
  - Mapbox 地球视角（globe 投影 + 大气层 `setFog`）与武汉城市视角自由切换
  - 地图自转开关（城市视角下自动停止自转）
- **城市三维场景**
  - 建筑楼层：`CityBuildingLayer`，按 `Elevation` 高度拉伸，含窗户亮色、扫光、悬停高亮动画
  - 道路网络：`LineLayer`，流线动画（trail）
  - 医院 POI：点图层渲染，支持按 `type` / `grade` / `area` 过滤
- **大屏控制中心**
  - 出行人口统计（柱状图）、实时公交在线（玫瑰图）、人口统计（饼图）、三甲医院 / 高校统计卡片
  - 控制中心按钮可整体隐藏 / 展开左右图表列
- **事故查询（框选 + 后端空间查询）**
  - 地图上拖拽绘制矩形，前端将矩形转为 bbox 调用后端 `GET /api/spatial/bbox`
  - 后端 PostGIS `ST_MakeEnvelope` + `ST_Intersects` 完成范围过滤，返回 GeoJSON
  - 结果在地图上高亮（点→雷达扫描效果 / 线→青色线 / 面→半透明填充），并以表格展示，点击行定位到该事故点
- **事故上报与状态流转**
  - 地图选点 + 表单提交，调用 `POST /api/Wuhan_events/` 落入数据库
  - 状态机 `reported → processing → closed`，通过 `PUT /api/Wuhan_events/{id}/status` 流转，非法流转返回 400
- **缓冲区分析（PostGIS）**
  - 后端 `ST_Buffer` 对目标事故点生成指定半径（米）缓冲区，`ST_DWithin` 判断圈内是否存在其他事故点
  - 前端 L7 `PolygonLayer` / `PointLayer` 渲染缓冲面与圈内高亮点
- **应急救援调度（KNN + 路径规划）**
  - `GET /api/Wuhan_events/{id}/nearest` 基于 `<->` 最近邻检索最近的 k 家医院（默认 3 家）
  - `GET /api/Wuhan_events/{id}/route?poi_id=` 基于 pgRouting `pgr_dijkstra` 规划事故点 → 医院的最快路径，返回距离、耗时与路径 GeoJSON
  - 前端事故列表「路线」按钮一键完成"找最近医院 + 画路线"，L7 `LineLayer` 渲染青色路径
- **事故黑点聚类**
  - `GET /api/Wuhan_events/clusters` 使用 `ST_ClusterDBSCAN` 聚合密集事故点，返回聚类中心、事故数与平均等级
- **热力分析**
  - 基于事故点密度的热力图组件，可独立开关
- **缓存（Cache-Aside，可选）**
  - Redis 缓存查询结果，TTL 120s / 空值 60s，单飞互斥锁防击穿；写操作后按 key 前缀清理
  - Redis 不可用时自动降级直查数据库，仅打 WARN 日志，不影响接口可用性
- **图层管理**
  - `useLayers` 注册 / 注销 / 显隐统一管理（建筑、道路、事件、医院图层）
- **测量工具与地图控件**
  - 面积测量、距离测量、清除；放大缩小、鼠标位置、全屏、主题切换
- **大屏自适应**
  - 基于 1920×1080 设计稿等比缩放（`ScreenScale`），任意窗口尺寸不挤压变形

## 🧱 技术栈

| 层 | 技术 |
| --- | --- |
| 前端框架 | Vue 3（Composition API + `<script setup>`） |
| 构建工具 | Vite（`/api` 代理到后端，解决跨域，支持 HMR） |
| 地图 / 可视化 | Mapbox GL、AntV L7、AntV L7 Maps / Component / Draw |
| 图表 | AntV G2 v5 |
| 空间计算（前端） | Turf.js（@turf/turf） |
| UI 组件 / HTTP | Element Plus、Axios |
| 后端（主） | Java 21、Spring Boot 3.5.6、MyBatis（SQL 全部在 XML）、HikariCP、Lombok |
| 后端（备） | Flask、flask-smorest、Flask-JWT-Extended、SQLAlchemy、geoalchemy2 |
| 缓存 | Redis（Lettuce 客户端，可选依赖，故障自动降级） |
| 数据库 / 空间 | PostgreSQL + PostGIS（空间查询）+ pgRouting（最短路径） |
| 热部署 | spring-boot-devtools（IDEA 保存即重启） |

## 📁 项目结构

```
Wuhan_Smartcity
├── .gitignore                 # 忽略 venv / __pycache__ / .env / logs / target 等
├── README.md
├── java                       # Spring Boot 后端（主，端口 5000）
│   ├── pom.xml                # 依赖（spring-boot-starter-web / mybatis / postgresql / devtools）
│   └── src/main
│       ├── java/com/wuhan/smartcity
│       │   ├── WuhanSmartcityApplication.java
│       │   ├── cache             # CacheService / CacheKeys（Cache-Aside + 单飞锁 + 降级）
│       │   ├── common            # ApiResponse / GeoJsonUtil / 异常与全局处理 / JTS 几何校验
│       │   ├── config            # 线程池 / 拦截器 / Web 配置
│       │   ├── controller        # Event / HospitalPois / Spatial / Buildings / Roads
│       │   ├── dto / entity      # 请求体与表映射实体（Lombok @Data）
│       │   └── mapper            # MyBatis 接口（SQL 在 resources/mapper/*.xml）
│       └── resources
│           ├── application.yml   # 端口、数据源、Redis、缓存 TTL、日志
│           └── mapper            # Event / HospitalPois / Route / Spatial 等 XML
├── backend                    # Flask 后端（备，同一数据库）
│   ├── run.py                 # 启动入口（127.0.0.1:5000）
│   ├── config.py / extensions.py / schemas.py
│   ├── services               # event_buffer / spatial_query
│   ├── app                    # model + blueprints（/api/Wuhan_* 与 /api/spatial）
│   ├── data                   # 原始 GeoJSON + 数据清洗 / 路网重建脚本
│   ├── venv                   # 虚拟环境（不入库）
│   └── .env                   # 数据库连接等敏感配置（不入库）
└── frontend
    └── smart-city             # Vue 3 前端
        ├── vite.config.js     # /api 代理 → http://127.0.0.1:5000
        ├── .env               # Mapbox Access Token
        ├── .env.development   # VITE_API_BASE_URL（留空，走代理）
        └── src
            ├── api            # Axios 封装与接口定义（含 nearest / route）
            ├── composables    # useSceneMap / useLayers / useEventBuffer / useBoxQuery
            └── components
                ├── MapContainer.vue   # Mapbox + L7 Scene 初始化（provide 共享场景）
                ├── MapControls.vue / ScreenScale.vue / LayerPanel
                ├── SmartCity          # 建筑 / 道路 / 医院图层，hooks/useHospitals
                └── ScreenPanel        # 图表面板 + 底部工具栏（事故查询 / 上报 / 热力 / 缓冲分析）
```

## 🚀 快速开始

### 环境要求

- Node.js ≥ 18（建议 20+）
- JDK ≥ 21、Maven ≥ 3.9（运行 Spring Boot 后端）
- Python ≥ 3.9（可选，运行 Flask 后端）
- PostgreSQL ≥ 12，并启用 **PostGIS** 与 **pgRouting** 扩展
- Redis（可选，未启动时缓存自动降级）

### 1. 准备数据库

```sql
CREATE DATABASE "Wuhan";
\c Wuhan
CREATE EXTENSION IF NOT EXISTS postgis;
CREATE EXTENSION IF NOT EXISTS pgrouting;   -- 路径规划依赖
```

核心表（SRID 4326）：`Wuhan_Buildings`、`Wuhan_roads`、`Wuhan_events`、`Wuhan_hospitalpois`，以及路网拓扑表 `roads_vertices` / `roads_noded`（由 `backend/data/rebuild_roads_topology.sql` 等脚本生成）。

> 路径规划依赖 `roads_noded` 的连通性。若 `pgr_dijkstra` 查不到路径，用 `pgr_connectedComponents` 检查是否被切成多个连通分量，再用 `backend/data/` 下的重建脚本（`rebuild_roads_topology.sql` / `normalize_roads_topology.sql`）调整容差重建拓扑。

### 2. 启动后端（Spring Boot，推荐）

```bash
cd java
mvn spring-boot:run
# 或打包运行
mvn clean package -DskipTests && java -jar target/smartcity-java-1.0.0.jar
# 也可在 IDEA 中直接运行 WuhanSmartcityApplication
```

默认监听 `http://127.0.0.1:5000`。已引入 `spring-boot-devtools`：

- IDEA 中开启 `Build project automatically` 与 `Allow auto-make to start even if developed application is currently running` 后，保存代码即自动重启（约 1~3 秒）
- 通过终端 `mvn spring-boot:run` 启动时，需保存后手动执行 `mvn compile` 才会触发重载
- 修改 `pom.xml`、启动类、端口等配置后仍建议手动重启一次

数据库连接在 `java/src/main/resources/application.yml`，可用环境变量覆盖（见下节）。

### 3. 启动后端（Flask，可选）

```bash
cd backend
venv\Scripts\python.exe run.py   # Windows 下务必使用项目虚拟环境
# 或双击 run.bat
```

> 两个后端共用同一数据库与 `/api` 路径、同一端口 5000，**同一时间只能启动一个**。

### 4. 启动前端

```bash
cd frontend/smart-city
npm install
npm run dev
```

打开终端输出的本地地址（默认 `http://localhost:5173`）即可访问，`/api` 请求由 Vite 代理到 `127.0.0.1:5000`。

> **注意**：前端依赖 Mapbox 底图，需保证 `frontend/smart-city/.env` 中的 `VITE_TOKEN` 有效。仓库内已内置示例 pk token，若失效请替换为自己的 Mapbox Access Token。

## 🔧 环境变量

| 文件 / 位置 | 变量 | 说明 |
| --- | --- | --- |
| `frontend/smart-city/.env` | `VITE_TOKEN` | Mapbox 访问令牌（公开 pk token） |
| `frontend/smart-city/.env.development` | `VITE_API_BASE_URL` | 留空：与 dev server 同源，跨域由 Vite 代理处理 |
| `java/.../application.yml` | `REDIS_HOST` / `REDIS_PORT` / `REDIS_PASSWORD` / `REDIS_DATABASE` | Redis 连接（默认 127.0.0.1:6379 无密码） |
| `java/.../application.yml` | `CACHE_TTL_SECONDS` / `CACHE_EMPTY_TTL_SECONDS` | 正常 / 空值缓存 TTL（默认 120s / 60s） |
| `java/.../application.yml` | `CACHE_LOCK_TTL_MILLIS` / `CACHE_LOCK_WAIT_MILLIS` | 单飞重建锁超时与等待时间 |
| `backend/.env` | `DATABASE_URL` | PostgreSQL 连接串（含凭据，**不入库**） |

> 生产环境请将数据库凭据改为环境变量注入，不要在 `application.yml` 中提交明文密码；并为 Mapbox token 配置 URL 白名单。

## 📡 接口说明

所有接口均返回统一信封：`{ "code": 0, "msg": "success", "data": ... }`。
`data` 为 GeoJSON `FeatureCollection`（空间查询类）或普通对象（增删改类）。路径前缀均为 `/api`。

### 交通事件

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | `/api/Wuhan_events/` | 事件列表（支持过滤，见下） |
| GET | `/api/Wuhan_events/{id}` | 按 id 获取单个事件 |
| GET | `/api/Wuhan_events/{id}/buffer?distance=1000` | **缓冲区分析**：目标点缓冲面 + 圈内其他事故点 |
| GET | `/api/Wuhan_events/{id}/nearest?type=hospital&k=3` | **最近设施**：KNN 检索最近 k 家医院（k 范围 1~20） |
| GET | `/api/Wuhan_events/{id}/route?poi_id=123` | **路径规划**：事故点 → 指定医院的最快路径（pgRouting） |
| GET | `/api/Wuhan_events/clusters?eps=1000&min_points=3` | **事故黑点聚类**：DBSCAN（eps 50~50000 米，min_points 2~20） |
| PUT | `/api/Wuhan_events/{id}/status` | 状态流转，body：`{"status":"processing"}`（reported → processing → closed） |
| POST | `/api/Wuhan_events/` | 新增事件 |
| DELETE | `/api/Wuhan_events/{id}` | 按 id 删除事件 |

列表过滤参数（均可选，组合生效）：

| 参数 | 说明 |
| --- | --- |
| `name` / `car_num` / `phone` / `event_num` / `area` | 字段模糊匹配 |
| `level` | 事故等级（0~5） |
| `status` | `reported` / `processing` / `closed` |
| `start_time` / `end_time` | 发生时间范围，格式 `2026-12-01 00:00:00`（严格大于 / 小于边界） |

`nearest` 返回示例：

```json
{
  "code": 0,
  "data": {
    "event_id": "d0c523b3-...",
    "event_name": "示例事故",
    "count": 3,
    "facilities": { "type": "FeatureCollection", "features": [ { "properties": { "id": 120, "name": "XX医院", "type": "hospital", "grade": "三甲", "area": "洪山区", "distance": 275.6 }, "geometry": { "...": "..." } } ] }
  }
}
```

`route` 返回示例：

```json
{
  "code": 0,
  "data": {
    "distance_m": 2764.2,
    "duration_s": 249,
    "route": { "type": "Feature", "properties": { "event_id": "...", "poi_id": 58 }, "geometry": { "type": "MultiLineString", "coordinates": [] } }
  }
}
```

> 边界与错误语义：事件 / POI 不存在 → 404；`k`、`eps`、`min_points` 越界 → 400；路网不连通 → 400 `两点之间路网不连通，无法规划路径`。

### 医院 POI

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | `/api/Wuhan_hospitalpois/` | 医院列表，支持 `type` / `name` / `grade` / `area` 过滤 |
| GET | `/api/Wuhan_hospitalpois/{id}` | 按 id 获取单个 POI |
| POST | `/api/Wuhan_hospitalpois/` | 新增 POI（`name`、`type`、`geom` 必填） |
| DELETE | `/api/Wuhan_hospitalpois/{id}` | 按 id 删除 POI |

### 建筑 / 道路

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | `/api/Wuhan_Buildings/` | 获取全部建筑（FeatureCollection） |
| GET | `/api/Wuhan_Buildings/{id}` | 按 id 获取单个建筑 |
| POST | `/api/Wuhan_Buildings/` | 新增建筑（`geom` 经 JTS 校验，2D 兼容处理） |
| DELETE | `/api/Wuhan_Buildings/{id}` | 按 id 删除建筑 |
| GET | `/api/Wuhan_roads/` | 获取全部道路（FeatureCollection） |
| GET | `/api/Wuhan_roads/{id}` | 按 id 获取单条道路 |
| POST / DELETE | `/api/Wuhan_roads/` | 新增 / 删除道路 |

### 空间查询（bbox）

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | `/api/spatial/bbox` | 按矩形范围查询要素，返回 FeatureCollection |

| 参数 | 必填 | 说明 |
| --- | --- | --- |
| `minx` / `miny` | 是 | 矩形左下角经纬度 |
| `maxx` / `maxy` | 是 | 矩形右上角经纬度 |
| `layer` | 否 | `events`（默认）/ `roads` / `buildings` |
| `limit` | 否 | 返回条数上限，默认 1000，最大 5000 |

```bash
curl "http://127.0.0.1:5000/api/spatial/bbox?layer=events&minx=114.35&miny=30.45&maxx=114.45&maxy=30.55"
```

> 后端使用 `ST_MakeEnvelope(minx,miny,maxx,maxy,4326)` + `ST_Intersects` 在数据库侧过滤；
> 需满足 `minx < maxx` 且 `miny < maxy`，否则返回 400。

## 🗂️ 数据说明

- 空间数据存于 PostgreSQL / PostGIS，坐标系 SRID 4326：
  - **Wuhan_Buildings**：`Polygon`，属性 `Elevation` 用于建筑高度拉伸（geom 为 2D）
  - **Wuhan_roads**：`LineString`，属性含 `osm_id`、`name`、`type`
  - **Wuhan_events**：`Point`，属性含 `id`（String UUID）、`name`、`level`、`car_num`、`phone`、`event_num`、`area`、`status`、`occurred_at`
  - **Wuhan_hospitalpois**：`Point`，属性含 `id`（整数）、`name`、`type`、`grade`、`area`
  - **roads_noded / roads_vertices**：pgRouting 拓扑表（`source` / `target` / `cost` / `reverse_cost`）
- `backend/data/` 下除原始 GeoJSON 外，还包含数据准备脚本：
  - `rebuild_roads_topology.sql` / `normalize_roads_topology.sql` / `clean_zero_edges.sql`：路网打断、拓扑重建与零长度边清理
  - `build_connectors.py` / `_insert_connectors.sql`：跨连通分量的连接件生成与入库
  - `clean_pois.py` / `update_poi_grade.sql`：POI 清洗与等级补全

## ⚠️ 注意事项

- **跨域**：不使用 CORS，开发环境由 Vite `server.proxy` 将 `/api` 转发到 `127.0.0.1:5000`。
- 前端 `request.js` 拦截器约定后端 `code === 0` 表示成功，非 0 时 reject（展示 `msg`）。
- `MapContainer.vue` 通过 `provide/inject`（`SCENE_MAP_KEY`）共享 L7 Scene 与 Mapbox Map 实例，需在 `MapContainer` 内使用 `useSceneMap`。
- 图层实例（L7 Layer）不要放进 Vue `reactive` / `ref`，避免代理破坏内部 `this` 指向（见 `useLayers.js` 注释）。
- 缓存为 Cache-Aside + 单飞互斥锁：查询先读 Redis，未命中回源并写回；写操作后按 key 前缀清理。Redis 不可用时自动降级直查数据库。
- MyBatis 映射的 SQL 全部位于 `java/src/main/resources/mapper/*.xml`，XML 中的 `<` / `->` 运算符需转义（如 `&lt;-&gt;`），否则启动时解析失败。
- 修改 Java 代码后需重新编译（devtools 会自动重启）；Flask 后端需使用虚拟环境解释器。
- `.env`、`venv/`、`logs/`、`java/target/` 已在 `.gitignore` 中，**不会入库**。

## 📄 License

仅用于学习与演示。
