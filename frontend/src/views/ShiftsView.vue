<script setup>
import { ref, computed, onMounted } from 'vue'
import { api, command, requestId } from '@/api/client'
import { workspace, money, labels, capabilities } from '@/services/workspace'
import PaginationBar from '@/components/PaginationBar.vue'

const shifts = ref([])
const page = ref(1)
const pageSize = 30
const pagedShifts = computed(() => shifts.value.slice((page.value - 1) * pageSize, page.value * pageSize))
const opening = ref('500000')
const counted = ref({})
const reason = ref('')
const loading = ref(true)
const error = ref('')
const message = ref('')
const busy = ref(false)
const keys = new Map()

async function load() {
  if (!workspace.branch) {
    loading.value = false
    return
  }
  loading.value = true
  error.value = ''
  try {
    shifts.value = await api('/api/v1/operations/shifts?branch=' + encodeURIComponent(workspace.branch))
  } catch (e) {
    error.value = e.message || 'Không tải được danh sách ca làm việc.'
  } finally {
    loading.value = false
  }
}

async function run(path, data) {
  busy.value = true
  error.value = ''
  message.value = ''
  const key = path + JSON.stringify(data)
  if (!keys.has(key)) keys.set(key, requestId())
  try {
    await command(path, { ...data, requestId: keys.get(key) })
    keys.delete(key)
    message.value = 'Hệ thống đã ghi nhận ca làm việc.'
    await load()
    await capabilities()
  } catch (e) {
    error.value = e.message || 'Không thực hiện được thao tác ca.'
  } finally {
    busy.value = false
  }
}

onMounted(load)
</script>

<template>
  <div class="max-w-[1440px] mx-auto p-6 lg:p-8 w-full flex flex-col gap-6">
    <!-- Header -->
    <div class="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
      <div>
        <h1 class="font-headline-lg text-[26px] font-bold text-[#294b3d] font-serif leading-tight">
          Ca làm &amp; Kiểm đếm tiền
        </h1>
        <p class="text-[13px] text-[#7a8076] mt-1">
          Số tiền mong đợi = tiền đầu ca + thu tiền mặt − hoàn tiền mặt + thu chi trong ca. Không tự nhập lại số hệ thống.
        </p>
      </div>
      <button
        type="button"
        :disabled="loading || busy"
        class="inline-flex items-center gap-1.5 px-4 py-2.5 rounded-[9px] bg-white border border-[#ced7c3] text-[#2f382f] text-[12px] font-semibold hover:bg-[#fafbf7] transition-colors disabled:opacity-50 self-start sm:self-auto"
        @click="load"
      >
        <span class="material-symbols-outlined text-[16px]">refresh</span>
        <span>Làm mới</span>
      </button>
    </div>

    <p v-if="error" role="alert" class="p-3.5 rounded-xl bg-[#fbebea] border border-[#f5c6c4] text-[#a23d39] text-[13px]">
      {{ error }}
    </p>
    <p v-if="message" role="status" class="p-3.5 rounded-xl bg-[#e8f5e9] border border-[#c8e6c9] text-[#2e7d32] text-[13px]">
      {{ message }}
    </p>

    <fieldset :disabled="busy" class="flex flex-col gap-6">
      <!-- Open Shift Card -->
      <section class="bg-white rounded-[14px] border border-[#e6e8df] p-5 shadow-[0_4px_20px_rgba(41,75,61,0.04)]">
        <h2 class="text-[15px] font-bold text-[#2f382f] mb-3">Mở ca làm việc mới</h2>
        <form
          class="flex flex-col sm:flex-row sm:items-end gap-3"
          @submit.prevent="run('/shifts', { branchId: workspace.branch, openingCash: String(opening) })"
        >
          <div class="flex-1 max-w-xs">
            <label class="block text-[11px] font-semibold text-[#7a8076] mb-1">Tiền mặt đầu ca (VND)</label>
            <input
              v-model="opening"
              type="number"
              min="0"
              step="1"
              required
              class="w-full h-10 px-3 rounded-lg border border-[#e6e8df] text-[14px] font-semibold text-[#294b3d] focus:outline-none focus:border-[#294b3d]"
            />
          </div>
          <button
            type="submit"
            class="h-10 px-5 rounded-lg bg-[#294b3d] text-white text-[12px] font-semibold hover:bg-[#1f382e] transition-colors shadow-sm"
          >
            Mở ca của tôi
          </button>
        </form>
      </section>

      <!-- Shifts List -->
      <div v-if="loading && !shifts.length" class="p-8 text-center text-[13px] text-[#7a8076]">
        Đang tải danh sách ca làm việc…
      </div>
      <div v-else-if="!shifts.length" class="p-8 text-center text-[13px] text-[#7a8076] bg-white rounded-[14px] border border-[#e6e8df]">
        Chưa có ca làm việc nào được ghi nhận tại chi nhánh này.
      </div>
      <div v-else class="grid grid-cols-1 md:grid-cols-2 gap-5">
        <section
          v-for="s in pagedShifts"
          :key="s.id"
          class="bg-white rounded-[14px] border border-[#e6e8df] p-5 shadow-[0_4px_20px_rgba(41,75,61,0.04)] flex flex-col gap-4"
        >
          <div class="flex items-start justify-between gap-2 pb-3 border-b border-[#f0f2eb]">
            <div>
              <h3 class="text-[16px] font-bold text-[#2f382f]">{{ s.operator_name }}</h3>
              <p class="text-[12px] text-[#7a8076] mt-0.5">
                Mở lúc {{ new Date(s.opened_at).toLocaleString('vi-VN') }}
              </p>
            </div>
            <span
              class="inline-flex items-center px-2.5 py-0.5 rounded-full text-[11px] font-semibold"
              :class="s.status === 'open' ? 'bg-[#dcfce7] text-[#15803d]' : 'bg-[#f1f5f9] text-[#475569]'"
            >
              {{ labels[s.status] || s.status }}
            </span>
          </div>

          <div class="grid grid-cols-2 gap-3 text-[13px]">
            <div class="p-3 rounded-xl bg-[#f7f8f3]">
              <span class="block text-[11px] text-[#7a8076]">Tiền đầu ca</span>
              <span class="font-bold text-[#2f382f]">{{ money(s.opening_cash) }}</span>
            </div>
            <div class="p-3 rounded-xl bg-[#f7f8f3]">
              <span class="block text-[11px] text-[#7a8076]">Tiền mong đợi</span>
              <span class="font-bold text-[#294b3d]">{{ money(s.expected_cash) }}</span>
            </div>
          </div>

          <div v-if="s.status === 'closed'" class="grid grid-cols-2 gap-3 text-[13px] pt-1">
            <div class="p-3 rounded-xl bg-[#fafbf7] border border-[#ebeee4]">
              <span class="block text-[11px] text-[#7a8076]">Kiểm đếm thực tế</span>
              <span class="font-bold text-[#2f382f]">{{ money(s.counted_cash) }}</span>
            </div>
            <div class="p-3 rounded-xl bg-[#fafbf7] border border-[#ebeee4]">
              <span class="block text-[11px] text-[#7a8076]">Chênh lệch</span>
              <span class="font-bold" :class="Number(s.difference) === 0 ? 'text-[#15803d]' : 'text-[#b91c1c]'">
                {{ money(s.difference) }}
              </span>
            </div>
          </div>

          <form
            v-else
            class="flex flex-col gap-3 pt-2 border-t border-[#f0f2eb]"
            @submit.prevent="run('/shifts/' + s.id + '/close', { countedCash: String(counted[s.id] ?? ''), reason })"
          >
            <div>
              <label class="block text-[11px] font-semibold text-[#7a8076] mb-1">Tiền mặt kiểm đếm thực tế (VND)</label>
              <input
                v-model="counted[s.id]"
                type="number"
                min="0"
                step="1"
                required
                class="w-full h-9 px-3 rounded-lg border border-[#e6e8df] text-[13px]"
              />
            </div>
            <div>
              <label class="block text-[11px] font-semibold text-[#7a8076] mb-1">Lý do / xác nhận quản lý nếu lệch</label>
              <input
                v-model="reason"
                maxlength="300"
                placeholder="Ghi chú kiểm đếm…"
                class="w-full h-9 px-3 rounded-lg border border-[#e6e8df] text-[13px]"
              />
            </div>
            <button
              type="submit"
              class="h-9 px-4 rounded-lg bg-[#294b3d] text-white text-[12px] font-semibold hover:bg-[#1f382e] self-end"
            >
              Kết ca &amp; chốt tiền
            </button>
          </form>
        </section>
      </div>
      <PaginationBar v-model:page="page" :page-size="pageSize" :total="shifts.length" class="rounded-[14px] border border-[#e6e8df]" />
    </fieldset>
  </div>
</template>
