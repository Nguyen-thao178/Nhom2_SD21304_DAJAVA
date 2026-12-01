<script setup>
import { computed } from 'vue'

const props = defineProps({
  page: { type: Number, required: true },
  pageSize: { type: Number, default: 30 },
  total: { type: Number, required: true },
})

const emit = defineEmits(['update:page'])

const totalPages = computed(() => Math.max(1, Math.ceil(props.total / props.pageSize)))
const startItem = computed(() => (props.total === 0 ? 0 : (props.page - 1) * props.pageSize + 1))
const endItem = computed(() => Math.min(props.total, props.page * props.pageSize))

function go(p) {
  if (p < 1 || p > totalPages.value || p === props.page) return
  emit('update:page', p)
}
</script>

<template>
  <div
    v-if="total > pageSize"
    class="flex flex-wrap items-center justify-between gap-3 px-4 py-3 border-t border-[#f0f2eb] bg-[#fafbf7] text-[12px] text-[#7a8076]"
  >
    <span>
      Hiển thị <strong class="text-[#2f382f]">{{ startItem }}–{{ endItem }}</strong> /
      <strong class="text-[#2f382f]">{{ total }}</strong> dòng
    </span>
    <div class="flex items-center gap-1.5">
      <button
        type="button"
        :disabled="page <= 1"
        class="px-3 py-1.5 rounded-lg border border-[#ced7c3] bg-white text-[#2f382f] font-semibold hover:bg-[#f2f4ec] disabled:opacity-40 disabled:cursor-not-allowed"
        @click="go(page - 1)"
      >
        Trước
      </button>
      <span class="px-2.5 font-semibold text-[#294b3d]">
        Trang {{ page }} / {{ totalPages }}
      </span>
      <button
        type="button"
        :disabled="page >= totalPages"
        class="px-3 py-1.5 rounded-lg border border-[#ced7c3] bg-white text-[#2f382f] font-semibold hover:bg-[#f2f4ec] disabled:opacity-40 disabled:cursor-not-allowed"
        @click="go(page + 1)"
      >
        Tiếp
      </button>
    </div>
  </div>
</template>
