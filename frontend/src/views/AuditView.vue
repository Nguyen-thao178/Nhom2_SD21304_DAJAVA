<script setup>
import { ref, computed, onMounted } from 'vue'
import { api } from '@/api/client'
import { workspace } from '@/services/workspace'
import { actionLabels, getTableLabel } from '@/services/catalogLabels'
import PaginationBar from '@/components/PaginationBar.vue'

const rows = ref([])
const page = ref(1)
const pageSize = 30
const pagedRows = computed(() => rows.value.slice((page.value - 1) * pageSize, page.value * pageSize))
const orders = ref([])
const invoice = ref('')
const error = ref('')
const busy = ref(false)

async function load() {
  if (!workspace.branch) return
  busy.value = true
  error.value = ''
  try {
    rows.value = await api(
      '/api/v1/operations/audit?' +
        new URLSearchParams({
          branch: workspace.branch,
          ...(invoice.value ? { invoice: invoice.value } : {}),
        }),
    )
  } catch (e) {
    error.value = e.message || 'Không tải được nhật ký hệ thống.'
  } finally {
    busy.value = false
  }
}

onMounted(async () => {
  if (!workspace.branch) return
  try {
    orders.value = await api('/api/v1/operations/orders?branch=' + encodeURIComponent(workspace.branch))
    await load()
  } catch (e) {
    error.value = e.message || 'Không tải được dữ liệu nhật ký.'
  }
})
</script>

<template>
  <div class="max-w-[1440px] mx-auto p-6 lg:p-8 w-full flex flex-col gap-6">
    <!-- Header -->
    <div class="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
      <div>
        <h1 class="font-headline-lg text-[26px] font-bold text-[#294b3d] font-serif leading-tight">
          Nhật ký &amp; Chuỗi trách nhiệm
        </h1>
        <p class="text-[13px] text-[#7a8076] mt-1">
          Hiển thị trước/sau và người thực hiện. Mật khẩu, PIN, token và khóa bí mật đã được loại bỏ. Việc đọc nhật ký cũng được ghi lại.
        </p>
      </div>
    </div>

    <!-- Filter Bar -->
    <div class="bg-white rounded-[14px] border border-[#e6e8df] p-4 shadow-[0_4px_20px_rgba(41,75,61,0.04)] flex flex-col sm:flex-row sm:items-end gap-3">
      <div class="flex-1 max-w-md">
        <label class="block text-[11px] font-semibold text-[#7a8076] mb-1">Lọc theo đơn hàng</label>
        <select v-model="invoice" class="w-full h-10 px-3 rounded-lg border border-[#e6e8df] text-[13px] bg-white">
          <option value="">Nhật ký chi nhánh, tối đa 300 sự kiện</option>
          <option v-for="o in orders" :key="o.id" :value="o.id">{{ o.invoice_no }}</option>
        </select>
      </div>
      <button
        type="button"
        :disabled="busy"
        class="h-10 px-5 rounded-lg bg-[#294b3d] text-white text-[12px] font-semibold hover:bg-[#1f382e] transition-colors disabled:opacity-50"
        @click="load"
      >
        {{ busy ? 'Đang tra cứu…' : 'Tra cứu' }}
      </button>
    </div>

    <p v-if="error" role="alert" class="p-3.5 rounded-xl bg-[#fbebea] border border-[#f5c6c4] text-[#a23d39] text-[13px]">
      {{ error }}
    </p>

    <div v-if="busy && !rows.length" class="p-8 text-center text-[13px] text-[#7a8076]">
      Đang tải nhật ký hệ thống…
    </div>
    <div v-else-if="!rows.length" class="p-8 text-center text-[13px] text-[#7a8076] bg-white rounded-[14px] border border-[#e6e8df]">
      Chưa có sự kiện nhật ký nào khớp điều kiện.
    </div>
    <div v-else class="flex flex-col gap-3">
      <article
        v-for="a in pagedRows"
        :key="a.id"
        class="bg-white rounded-[14px] border border-[#e6e8df] p-4 shadow-[0_2px_10px_rgba(41,75,61,0.03)] flex flex-col gap-2"
      >
        <div class="flex flex-wrap items-center justify-between gap-2">
          <h2 class="text-[14px] font-bold text-[#294b3d]">
            {{ actionLabels[a.action] || a.action }} · <span class="text-[#2f382f]">{{ a.actor_name || 'Hệ thống' }}</span>
          </h2>
          <span class="text-[11px] text-[#7a8076]">
            {{ new Date(a.created_at).toLocaleString('vi-VN') }}
          </span>
        </div>
        <p class="text-[12px] text-[#7a8076]">
          Phân mục: <span class="font-semibold text-[#2f382f]">{{ getTableLabel(a.entity_type) }}</span>
          <span v-if="a.request_id" class="ml-2 text-[11px]">· Mã yêu cầu {{ a.request_id }}</span>
        </p>
        <p v-if="a.reason" class="text-[12px] text-[#2f382f] bg-[#f7f8f3] px-3 py-1.5 rounded-lg">
          Lý do: {{ a.reason }}
        </p>
        <details class="text-[12px] mt-1">
          <summary class="cursor-pointer font-semibold text-[#294b3d] hover:underline">
            Nội dung trước và sau
          </summary>
          <div class="grid grid-cols-1 md:grid-cols-2 gap-3 mt-2">
            <div>
              <h3 class="text-[11px] font-bold uppercase text-[#7a8076] mb-1">Trước</h3>
              <pre class="p-2.5 rounded-lg bg-[#f7f8f3] border border-[#ebeee4] text-[11px] overflow-x-auto">{{ JSON.stringify(a.before_data, null, 2) }}</pre>
            </div>
            <div>
              <h3 class="text-[11px] font-bold uppercase text-[#7a8076] mb-1">Sau</h3>
              <pre class="p-2.5 rounded-lg bg-[#f7f8f3] border border-[#ebeee4] text-[11px] overflow-x-auto">{{ JSON.stringify(a.after_data, null, 2) }}</pre>
            </div>
          </div>
        </details>
      </article>
      <PaginationBar v-model:page="page" :page-size="pageSize" :total="rows.length" class="rounded-[14px] border border-[#e6e8df]" />
    </div>
  </div>
</template>
