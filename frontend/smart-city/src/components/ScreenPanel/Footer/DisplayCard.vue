<template>
  <div class="display-card">
    <!-- 关闭按钮: 右上角, 通知父组件关闭结果表格 -->
    <button class="close-btn" @click="$emit('close')" aria-label="关闭">
      ✕
    </button>
    <el-table
      :data="computedData"
      size="small"
      :max-height="400"
      @row-click="rowClick"
    >
      <el-table-column prop="event_num" label="事件编号"></el-table-column>
      <el-table-column prop="name" label="类型"></el-table-column>
      <el-table-column prop="status" label="状态">
        <template #default="{ row }">
          <el-tag :type="STATUS_TAG[row.status]?.type" size="small">
            {{ STATUS_TAG[row.status]?.text || row.status }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="操作" fixed="right" width="150">
        <template #default="{ row }">
          <!-- 更新按钮：下拉只列出状态机允许流转到的目标状态 -->
          <el-dropdown
            v-if="NEXT_OPTIONS[row.status]?.length"
            trigger="click"
            @command="(target) => changeStatus(row, target)"
          >
            <el-button size="small" type="warning" link @click.stop>更新</el-button>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item
                  v-for="opt in NEXT_OPTIONS[row.status]"
                  :key="opt.to"
                  :command="opt.to"
                >
                  {{ opt.text }}
                </el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
          <span v-else>已结案</span>
          <!-- 查最近医院：与事件状态无关，任何事件都可做应急调度 -->
          <el-button size="small" type="danger" link @click.stop="findNearest(row)">
            找邻近医院
          </el-button>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="70">
        <template #default="{ row }">
          <el-button size="small" type="success" link @click.stop="routeToNearestHospital(row)">路线</el-button>
        </template>
      </el-table-column>
    </el-table>

    <!-- 最近医院结果弹窗 -->
    <el-dialog
      v-model="nearestVisible"
      :title="`「${nearestEventName}」最近的 ${nearestList.length} 家医院`"
      width="560px"
      append-to-body
      @closed="clearNearestLayers"
    >
      <el-table :data="nearestList" size="small">
        <el-table-column prop="name" label="医院" min-width="200" show-overflow-tooltip />
        <el-table-column prop="grade" label="等级" width="110">
          <template #default="{ row }">
            <el-tag v-if="row.grade === '三级甲等'" type="danger" size="small">三甲</el-tag>
            <span v-else>{{ row.grade || '—' }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="area" label="辖区" width="90" />
        <el-table-column label="直线距离" width="100">
          <template #default="{ row }">
            {{ formatDistance(row.distance) }}
          </template>
        </el-table-column>
      </el-table>
    </el-dialog>
  </div>
</template>
<script setup>
import { ref, computed, onBeforeUnmount } from 'vue'
import { PointLayer, LineLayer } from '@antv/l7'
import { useSceneMap } from '@/composables/useSceneMap'
import { updateEventStatus, getNearestFacilities, getRoute } from '@/api'
import { ElMessage } from 'element-plus'

const sceneMap = useSceneMap()
let markLayer = null
let routeLayer = null
const STATUS_TAG = {
  reported:   { text: '已上报', type: 'danger' },
  processing: { text: '处置中', type: 'warning' },
  closed:     { text: '已结案', type: 'success' },
}
// 与后端状态机一致：reported → processing → closed，closed 为终态
const NEXT_OPTIONS = {
  reported:   [{ to: 'processing', text: '处置中' }],
  processing: [{ to: 'closed',     text: '已结案' }],
  closed:     [],
}

// 流转成功后就地更新行数据（不调列表接口，体验更顺滑）
async function changeStatus(row, target) {
  await updateEventStatus(row.id, target)
  row.status = target
  ElMessage.success(`已更新为「${STATUS_TAG[target].text}」`)
}

// ================= 最近医院（应急调度） =================
const nearestVisible = ref(false)
const nearestEventName = ref('')
const nearestList = ref([])
let nearestLayers = []

// 距离格式化：1000m 以上显示 km
function formatDistance(m) {
  if (m == null) return '—'
  return m >= 1000 ? (m / 1000).toFixed(1) + ' km' : Math.round(m) + ' m'
}

// 点「找医院」：调 KNN 接口，弹窗列表 + 地图上画医院点和连线
async function findNearest(row) {
  try {
    // request.js 拦截器已拆信封，直接返回 ApiResponse 的 data
    const data = await getNearestFacilities(row.id, { type: 'hospital', k: 3 })
    nearestEventName.value = data.event_name
    nearestList.value = data.facilities.features.map((f) => f.properties)
    nearestVisible.value = true
    drawNearest(row.geometry.coordinates, data.facilities)
  } catch (e) {
    ElMessage.error(e.message || '最近医院查询失败')
  }
}

// 点「路线」：先取该事故点最近的 1 家医院，再规划事故点 → 医院的最快路径
async function routeToNearestHospital(row) {
  try {
    const nearest = await getNearestFacilities(row.id, { type: 'hospital', k: 1 })
    const hospital = nearest.facilities.features[0]?.properties
    if (!hospital) {
      ElMessage.warning('该事故点附近没有可用医院')
      return
    }
    await planRoute(row.id, hospital.id, hospital.name)
  } catch (e) {
    ElMessage.error(e.message || '路径规划失败')
  }
}

// 规划指定事故点 → 指定医院的路径并画线
async function planRoute(eventId, poiId, hospitalName = '') {
  try {
    const data = await getRoute(eventId, poiId)
    const { scene } = sceneMap.value || {}
    if (scene && data.route) {
      if (routeLayer) scene.removeLayer(routeLayer)
      routeLayer = new LineLayer({ zIndex: 7 })
        .source({ type: 'FeatureCollection', features: [data.route] })
        .shape('line')
        .size(5)
        .color('#00ffcc')
        .style({ opacity: 0.95 })
      scene.addLayer(routeLayer)
    }
    const km = (data.distance_m / 1000).toFixed(1)
    const min = Math.max(1, Math.round(data.duration_s / 60))
    ElMessage.success(`最快路线约 ${km} km，预计 ${min} 分钟${hospitalName ? `（前往 ${hospitalName}）` : ''}`)
  } catch (e) {
    ElMessage.error(e.message || '路径规划失败')
  }
}

// 地图可视化：金色医院点 + 事故点到每家医院的红色虚线
function drawNearest(eventCoord, facilitiesFC) {
  const { scene, map } = sceneMap.value || {}
  if (!scene) return
  clearNearestLayers()

  // 1. 医院点位（KNN 接口返回的 FeatureCollection 直接喂给 L7）
  const hospitalLayer = new PointLayer()
    .source(facilitiesFC)
    .shape('circle')
    .size(12)
    .color('#FFD700')
    .style({ stroke: '#fff', strokeWidth: 2 })

  // 2. 事故点 → 各医院的连线
  const lineData = {
    type: 'FeatureCollection',
    features: facilitiesFC.features.map((f) => ({
      type: 'Feature',
      properties: {},
      geometry: {
        type: 'LineString',
        coordinates: [eventCoord, f.geometry.coordinates],
      },
    })),
  }
  const lineLayer = new LineLayer()
    .source(lineData)
    .shape('line')
    .size(2)
    .color('#ff4d4f')
    .style({ opacity: 0.85 })

  scene.addLayer(hospitalLayer)
  scene.addLayer(lineLayer)
  nearestLayers = [hospitalLayer, lineLayer]

  // 3. 飞到事故点，zoom 稍低让连线都进视野
  map?.flyTo({ center: eventCoord, zoom: 13, speed: 1, pitch: 30 })
}

// 清理连线图层（弹窗关闭 / 组件卸载时调用）
function clearNearestLayers() {
  const scene = sceneMap.value?.scene
  nearestLayers.forEach((l) => scene?.removeLayer(l))
  nearestLayers = []
  routeLayer && scene?.removeLayer(routeLayer)
}

const props = defineProps({
  tableData: {
    type: Array,
  },
})

// 关闭按钮事件
defineEmits(['close'])

const computedData = computed(() => {
  return props.tableData.map((row) => {
    const {
      geometry,
      properties: { event_num, name, status, id },
    } = row
    return { geometry, event_num, name, status, id }
  })
})

// 点击行: 在地图上标记事故点并飞行过去
function rowClick(row) {
  const { scene, map } = sceneMap.value
  if (!scene || !map) return

  markLayer && scene.removeLayer(markLayer)

  // 1. 根据坐标绘制普通圆点(带脉冲动画)
  const data = {
    type: 'FeatureCollection',
    features: [
      {
        type: 'Feature',
        geometry: {
          type: 'Point',
          coordinates: row.geometry.coordinates,
        },
      },
    ],
  }
  markLayer = new PointLayer()
    .source(data)
    .shape('circle')
    .size(50)
    .color('#f00')
    .animate(true)
  scene.addLayer(markLayer)

  // 2. 根据坐标飞行(切换视角)
  map.flyTo({
    center: row.geometry.coordinates,
    zoom: 15,
    speed: 1,
    pitch: 30,
  })
}

onBeforeUnmount(() => {
  markLayer && sceneMap.value?.scene.removeLayer(markLayer)
  clearNearestLayers()
})
</script>
<style scoped>
.display-card {
  position: fixed;
  left: 50%;
  transform: translateX(-50%);
  bottom: 90px;
  min-width: 320px;
  background: #53697670;
  border-radius: 4px;
  box-shadow: 0 0 5px 3px #333;
  z-index: 10;
}

/* 关闭按钮: 右上角悬浮, 层级高于表格固定列(否则点击会被操作列挡住) */
.close-btn {
  position: absolute;
  top: 4px;
  right: 4px;
  width: 20px;
  height: 20px;
  border: none;
  border-radius: 4px;
  background: rgba(255, 255, 255, 0.15);
  color: #fff;
  font-size: 12px;
  line-height: 1;
  cursor: pointer;
  z-index: 10;
}
.close-btn:hover {
  background: rgba(255, 255, 255, 0.3);
}

:deep(.el-table) {
  background-color: transparent;
  /* Element Plus 暗色表格: 通过官方 CSS 变量统一配色 */
  --el-table-bg-color: transparent;
  --el-table-tr-bg-color: transparent;
  --el-table-header-bg-color: rgba(0, 0, 0, 0.25);
  --el-table-header-text-color: #fff;
  --el-table-text-color: #fff;
  --el-table-row-hover-bg-color: rgba(255, 255, 255, 0.08);
  --el-table-border-color: rgba(255, 255, 255, 0.15);
}

:deep(.el-table tr) {
  background-color: transparent;
  color: #fff;
  cursor: pointer;
}

:deep(.el-table th.el-table__cell) {
  background-color: transparent;
}

:deep(.el-table td.el-table__cell) {
  border-bottom: none;
}

:deep(.el-table__inner-wrapper::before) {
  height: 0;
}

/* 固定列在滚动时保持暗色背景(否则透出默认白底) */
:deep(.el-table .el-table-fixed-column--right) {
  background-color: rgba(0, 0, 0, 0.25);
}
</style>

