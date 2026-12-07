import { ref } from 'vue'

/** 城市视角中心（与 ViewSwitch 保持一致） */
export const CITY_CENTER = [114.3, 30.5]

/**
 * 自转开关（模块级单例）。
 * RotationButton 控制它，事故查询 / 缓冲区分析 / 测量 / 视角切换等工具也会在开始时调用
 * pauseRotation()，避免自转循环里的 jumpTo 打断工具触发的 flyTo。
 */
export const rotationEnabled = ref(true)

export function pauseRotation() {
  rotationEnabled.value = false
}

export function toggleRotation() {
  rotationEnabled.value = !rotationEnabled.value
}

/**
 * 暂停自转并飞到城市视角。
 * 返回的 Promise 在相机停止（moveend）后 resolve，绘制类工具应等它完成后再 enable，
 * 否则地图仍在飞行时点击，绘制点会与鼠标位置错位。
 */
export function flyToCity(map, { zoom = 14, pitch = 30 } = {}) {
  pauseRotation()
  return new Promise((resolve) => {
    if (!map) return resolve()

    // 已经处在目标视角：无需动画，直接返回
    const center = map.getCenter()
    const same =
      Math.abs(center.lng - CITY_CENTER[0]) < 1e-4 &&
      Math.abs(center.lat - CITY_CENTER[1]) < 1e-4 &&
      Math.abs(map.getZoom() - zoom) < 0.01 &&
      Math.abs(map.getPitch() - pitch) < 0.1
    if (same) return resolve()

    let done = false
    let timer = null
    const finish = () => {
      if (done) return
      done = true
      clearTimeout(timer)
      map.off('moveend', finish)
      resolve()
    }

    map.once('moveend', finish)
    map.flyTo({ center: CITY_CENTER, zoom, pitch })
    // 兜底：远距离飞行时间较长，避免在相机未停稳时提前启用绘制
    timer = setTimeout(finish, 8000)
  })
}
