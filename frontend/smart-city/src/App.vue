<template>
  <!-- 地图全屏渲染（不参与 transform 缩放，保证鼠标坐标与经纬度一致）；
       UI 层单独等比缩放后叠加在地图之上 -->
  <MapContainer>
    <ScreenScale>
      <SmartCity></SmartCity>
      <ScreenPanel></ScreenPanel>
      <MapControls></MapControls>
      <LayerPanel></LayerPanel>
    </ScreenScale>
  </MapContainer>
</template>
<script setup>
import MapContainer from './components/MapContainer.vue'
import SmartCity from './components/SmartCity/index.vue'
import MapControls from './components/MapControls.vue'
import ScreenScale from './components/ScreenScale.vue'
import ScreenPanel from './components/ScreenPanel/ScreenPanel.vue'
import LayerPanel from './components/LayerPanel/index.vue'
</script>
<style></style>
