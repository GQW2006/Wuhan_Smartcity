<template>
  <div class="item">
    <button
      class="toggle-btn"
      :class="{ active: active }"
      @click="toggle"
      title="热力分析"
    >
      <img class="btn-icon" src="@/assets/icons/monitor.svg" alt="热力分析" />
    </button>
    <p>热力分析</p>
  </div>
</template>

<script setup>
import { ref, watch, onBeforeUnmount } from 'vue'
import { HeatmapLayer, PointLayer } from '@antv/l7'
import { ElMessage } from 'element-plus'
import { useSceneMap } from '@/composables/useSceneMap'
import { getEvents, getEventClusters } from '@/api'

const sceneMap = useSceneMap()
let scene = null
const active = ref(false)
let layers = []

watch(sceneMap, (val) => { if (val) scene = val.scene }, { immediate: true })

// 开关：激活时拉数据建两层，再点移除
const toggle = async () => {
  if (!scene) return
  if (active.value) {
    clearLayers()
    active.value = false
    return
  }

  try {
    // 1. 热力图：全量事件点，level 作权重，GPU 渲染密度
    const eventsFC = await getEvents()
    const heatmapLayer = new HeatmapLayer({ zIndex: 4 })
      .source(eventsFC)
      .shape('heatmap')
      .size('level', [0, 1])
      .style({
        intensity: 3,
        radius: 15,
        rampColors: {
          colors: ['#0A3161', '#3B8FF3', '#67C23A', '#F5A623', '#F5222D'],
          positions: [0, 0.3, 0.5, 0.7, 1],
        },
      })

    // 2. DBSCAN 聚类黑点：圆点大小=事故数，颜色=平均等级，数字标注
    const clustersFC = await getEventClusters({ eps: 500, min_points: 3 })
    const clusterLayer = new PointLayer({ zIndex: 5 })
      .source(clustersFC)
      .shape('circle')
      .size('count', (c) => 10 + c * 2)
      .color('avg_level', (l) => (l >= 3 ? '#F5222D' : l >= 1.5 ? '#F5A623' : '#67C23A'))
      .style({ opacity: 0.85, stroke: '#fff', strokeWidth: 1 })

    const labelLayer = new PointLayer({ zIndex: 6 })
      .source(clustersFC)
      .shape('count', 'text')
      .size(12)
      .color('#fff')

    layers = [heatmapLayer, clusterLayer, labelLayer]
    layers.forEach((l) => scene.addLayer(l))
    active.value = true
    ElMessage.success(`热力图已生成，识别出 ${clustersFC.features.length} 个事故黑点`)
  } catch (e) {
    ElMessage.error(e.message || '热力分析失败')
  }
}

const clearLayers = () => {
  layers.forEach((l) => scene?.removeLayer(l))
  layers = []
}

onBeforeUnmount(clearLayers)
</script>
