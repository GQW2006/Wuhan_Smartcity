import { getPois } from '@/api'
import { PointLayer } from '@antv/l7'

// 等级 -> 颜色（三甲金色最醒目，应急专科紫色，未定级青，基层医疗灰）
const GRADE_COLORS = {
  三级甲等: '#FFD700',
  应急专科医院: '#B565D8',
  未定级: '#19c3ff',
  基层医疗: '#8a9aad',
}

export default async () => {
  const poi_data = await getPois() // 全部类型；只要医院就传 { type: 'hospital' }

  const hospital_layer = new PointLayer({
    name: '武汉医院分布',
    zIndex: 5,
  })

  hospital_layer
    .source(poi_data)
    .shape('circle')
    .size('grade', (grade) => (grade === '三级甲等' ? 8 : 5)) // 三甲点更大
    .color('grade', (grade) => GRADE_COLORS[grade] || '#19c3ff')
    .active({ color: '#0ff', mix: 0.5 })
    .style({
      opacity: 0.9,
      strokeWidth: 1,
      stroke: '#fff',
    })

  return hospital_layer
}
