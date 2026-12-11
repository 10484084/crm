<script setup lang="ts">
import { onMounted, ref } from 'vue'

const canvas = ref<HTMLCanvasElement>()
let context: CanvasRenderingContext2D | null = null
let drawing = false
let drawn = false

function point(event: PointerEvent) {
  const rect = canvas.value!.getBoundingClientRect()
  return {
    x: (event.clientX - rect.left) * (canvas.value!.width / rect.width),
    y: (event.clientY - rect.top) * (canvas.value!.height / rect.height)
  }
}

function start(event: PointerEvent) {
  if (!context || !canvas.value) return
  event.preventDefault()
  canvas.value.setPointerCapture(event.pointerId)
  const p = point(event)
  drawing = true
  drawn = true
  context.beginPath()
  context.moveTo(p.x, p.y)
  context.lineTo(p.x + 0.01, p.y + 0.01)
  context.stroke()
}

function move(event: PointerEvent) {
  if (!drawing || !context) return
  event.preventDefault()
  const p = point(event)
  context.lineTo(p.x, p.y)
  context.stroke()
}

function end() {
  drawing = false
}

function clear() {
  if (!context || !canvas.value) return
  context.fillStyle = '#ffffff'
  context.fillRect(0, 0, canvas.value.width, canvas.value.height)
  drawn = false
}

function isEmpty() {
  return !drawn
}

function getDataUrl() {
  return drawn && canvas.value ? canvas.value.toDataURL('image/png') : ''
}

onMounted(() => {
  if (!canvas.value) return
  canvas.value.width = 720
  canvas.value.height = 260
  context = canvas.value.getContext('2d')
  if (!context) return
  context.lineWidth = 5
  context.lineCap = 'round'
  context.lineJoin = 'round'
  context.strokeStyle = '#0f172a'
  clear()
})

defineExpose({ clear, isEmpty, getDataUrl })
</script>

<template>
  <canvas
    ref="canvas"
    class="signature-canvas"
    @pointerdown="start"
    @pointermove="move"
    @pointerup="end"
    @pointercancel="end"
  />
</template>

<style scoped>
.signature-canvas {
  display: block;
  width: 100%;
  height: 140px;
  border: 1px dashed #cbd5e1;
  border-radius: 10px;
  background: #fff;
  touch-action: none;
}
</style>
