<template>
  <div class="item">
    <button
      class="toggle-btn"
      :class="{ active: picking }"
      @click="startPick"
      title="新增事故"
    >
      <img class="btn-icon" src="@/assets/icons/crosshair.svg" alt="新增事故" />
    </button>
    <p>新增事故</p>

    <!-- 事故信息表单 -->
    <el-dialog
      v-model="dialogVisible"
      title="上报交通事故"
      width="420px"
      :close-on-click-modal="false"
      append-to-body
    >
      <el-form ref="formRef" :model="form" :rules="rules" label-width="90px">
        <el-form-item label="事故类型" prop="name">
          <el-input v-model="form.name" placeholder="如：追尾 / 剐蹭 / 翻车" />
        </el-form-item>
        <el-form-item label="事故等级" prop="level">
          <el-select v-model="form.level" placeholder="0~5，越大越严重" style="width: 100%">
            <el-option v-for="n in 6" :key="n - 1" :label="`${n - 1} 级`" :value="n - 1" />
          </el-select>
        </el-form-item>
        <el-form-item label="车牌号" prop="car_num">
          <el-input v-model="form.car_num" placeholder="如：鄂A12345" />
        </el-form-item>
        <el-form-item label="联系电话" prop="phone">
          <el-input v-model="form.phone" />
        </el-form-item>
        <el-form-item label="事件编号" prop="event_num">
          <el-input v-model="form.event_num" />
        </el-form-item>
        <el-form-item label="所属辖区" prop="area">
          <el-select v-model="form.area" placeholder="选择行政区" style="width: 100%">
            <el-option v-for="d in DISTRICTS" :key="d" :label="d" :value="d" />
          </el-select>
        </el-form-item>
        <el-form-item label="位置">
          <el-input :model-value="lngLatText" disabled />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submit">上报</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, computed, watch, onBeforeUnmount } from 'vue'
import { ElMessage } from 'element-plus'
import { useSceneMap } from '@/composables/useSceneMap'
import { createEvent } from '@/api'

const DISTRICTS = [
  '江岸区', '江汉区', '硚口区', '汉阳区', '武昌区', '青山区', '洪山区',
  '东西湖区', '汉南区', '蔡甸区', '江夏区', '黄陂区', '新洲区',
]

const sceneMap = useSceneMap()
let map = null

const picking = ref(false) // 是否处于选点模式
const dialogVisible = ref(false)
const submitting = ref(false)
const formRef = ref(null)
const lngLat = ref(null) // 选中的 [lng, lat]

const form = reactive({
  name: '',
  level: null,
  car_num: '',
  phone: '',
  event_num: '',
  area: '',
})

// 与后端必填校验保持一致（7 项全必填，level 0~5）
const rules = {
  name: [{ required: true, message: '请填写事故类型', trigger: 'blur' }],
  level: [{ required: true, message: '请选择等级', trigger: 'change' }],
  car_num: [{ required: true, message: '请填写车牌号', trigger: 'blur' }],
  phone: [{ required: true, message: '请填写联系电话', trigger: 'blur' }],
  event_num: [{ required: true, message: '请填写事件编号', trigger: 'blur' }],
  area: [{ required: true, message: '请选择辖区', trigger: 'change' }],
}

const lngLatText = computed(() =>
  lngLat.value ? `${lngLat.value[0].toFixed(6)}, ${lngLat.value[1].toFixed(6)}` : '',
)

watch(sceneMap, (val) => { if (val) map = val.map }, { immediate: true })

// 进入选点模式：鼠标变十字，点一次地图即取坐标；再点按钮取消
const startPick = () => {
  if (!map) return
  if (picking.value) {
    cancelPick()
    return
  }

  picking.value = true
  map.getCanvas().style.cursor = 'crosshair'
  ElMessage.info('请在地图上点击事故发生位置')
  map.once('click', onMapClick)
}

const onMapClick = (e) => {
  picking.value = false
  map.getCanvas().style.cursor = ''
  lngLat.value = [e.lngLat.lng, e.lngLat.lat]
  // 事件编号自动带出，允许修改：EV + 时间戳
  form.event_num = 'EV' + Date.now()
  dialogVisible.value = true
}

const cancelPick = () => {
  picking.value = false
  if (map) map.getCanvas().style.cursor = ''
}

const submit = async () => {
  await formRef.value.validate() // 校验不过会抛异常中断
  submitting.value = true
  try {
    await createEvent({
      name: form.name,
      level: form.level,
      car_num: form.car_num,
      phone: form.phone,
      event_num: form.event_num,
      area: form.area,
      geom: { type: 'Point', coordinates: lngLat.value },
    })
    ElMessage.success('事故已上报，状态：已上报')
    dialogVisible.value = false
    formRef.value.resetFields()
    lngLat.value = null
    // 后端 POST 成功后已自动清 EVENTS/SPATIAL 缓存，
    // 下次框选查询即可看到新事故，无需前端手动刷新
  } finally {
    submitting.value = false
  }
}

onBeforeUnmount(() => cancelPick())
</script>
