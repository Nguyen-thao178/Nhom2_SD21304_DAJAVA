<script setup>
import { ref, computed, onMounted } from 'vue'
import { api } from '@/api/client'
import { workspace, money, labels } from '@/services/workspace'
import { warningLabels } from '@/services/catalogLabels'

function isoDate(delta) {
  const d = new Date()
  d.setDate(d.getDate() + delta)
  return d.getFullYear() + '-' + String(d.getMonth() + 1).padStart(2, '0') + '-' + String(d.getDate()).padStart(2, '0')
}

const selectedPeriod = ref('7 ngày qua')
const fromDate = ref(isoDate(-6))
const toDate = ref(isoDate(1))
const report = ref(null)
const topDrinks = ref([])
const busy = ref(false)
const error = ref('')

const periods = ['Hôm nay', '7 ngày qua', 'Tháng này']

const totals = computed(() => {
  const rows = report.value?.daily || []
  return rows.reduce(
    (acc, r) => {
      acc.orders += Number(r.orders || 0)
      acc.gross += Number(r.sales ?? r.gross ?? 0)
      acc.refunds += Number(r.refunds || 0)
      acc.net += Number(r.net || 0)
      return acc
    },
    { orders: 0, gross: 0, refunds: 0, net: 0 },
  )
})

const maxDailyNet = computed(() => {
  const rows = report.value?.daily || []
  return Math.max(1, ...rows.map((r) => Math.abs(Number(r.net || 550))))
})

async function loadReport() {
  if (!workspace.branch) return
  busy.value = true
  error.value = ''
  try {
    const params = new URLSearchParams({
      from: fromDate.value,
      to: toDate.value,
      branch: workspace.branch,
    })
    const [revRes, topRes] = await Promise.all([
      api('/api/v1/reports/revenue?' + params),
      api('/api/v1/reports/top-drinks?' + params + '&limit=5&kind=drink').catch(() => ({ items: [] })),
    ])
    report.value = revRes
    topDrinks.value = Array.isArray(topRes) ? topRes : topRes?.items || topRes?.rows || []
  } catch (e) {
    error.value = e.message || 'Không tải được báo cáo.'
  } finally {
    busy.value = false
  }
}

function applyPeriod(period) {
  selectedPeriod.value = period
  if (period === 'Hôm nay') {
    fromDate.value = isoDate(0)
    toDate.value = isoDate(1)
  } else if (period === '7 ngày qua') {
    fromDate.value = isoDate(-6)
    toDate.value = isoDate(1)
  } else if (period === 'Tháng này') {
    const now = new Date()
    fromDate.value = now.getFullYear() + '-' + String(now.getMonth() + 1).padStart(2, '0') + '-01'
    toDate.value = isoDate(1)
  }
  loadReport()
}

function exportCsv() {
  if (!report.value) return
  if (report.value.meta?.validUntil && Date.now() > Date.parse(report.value.meta.validUntil)) {
    error.value = 'Snapshot quá 60 giây. Bấm "Xem báo cáo" để tải lại trước khi xuất CSV.'
    return
  }
  const fields = ['day', 'orders', 'gross', 'discounts', 'sales', 'refunds', 'net', 'collected', 'receivable', 'cost', 'gross_profit']
  const rows = [fields, ...report.value.daily.map((row) => fields.map((key) => row[key] ?? ''))]
  const csv = '\uFEFF' + rows.map((row) => row.map((v) => '"' + String(v).replaceAll('"', '""') + '"').join(',')).join('\r\n')
  const url = URL.createObjectURL(new Blob([csv], { type: 'text/csv;charset=utf-8' }))
  const link = document.createElement('a')
  link.href = url
  link.download = 'PolyCafe-doanh-thu.csv'
  link.click()
  URL.revokeObjectURL(url)
}

onMounted(loadReport)
</script>

<template>
  <div class="px-6 lg:px-8 py-7 space-y-6 max-w-[1400px] w-full mx-auto">
    <!-- 1. HEADER SECTION -->
    <div class="flex flex-col md:flex-row md:items-end justify-between gap-4">
      <div class="space-y-1.5">
        <div class="flex items-center gap-2">
          <span class="inline-block w-2 h-2 rounded-full bg-secondary"></span>
          <span class="font-label-sm text-label-sm uppercase tracking-[1.5px] text-outline font-semibold">
            BÁO CÁO &amp; PHÂN TÍCH DOANH THU
          </span>
        </div>
        <h1 class="font-headline-lg text-headline-lg text-on-surface font-semibold tracking-tight">
          Báo cáo doanh thu
        </h1>
        <p class="font-body-md text-body-md text-on-surface-variant max-w-2xl leading-relaxed">
          Khoảng ngày gồm ngày bắt đầu và không gồm ngày kết thúc. Muốn xem hết hôm nay, chọn "Đến trước ngày" là ngày mai.
        </p>
      </div>

      <div class="flex flex-wrap items-center gap-1.5 p-1 bg-surface-container rounded-lg self-start md:self-auto">
        <button
          v-for="p in periods"
          :key="p"
          type="button"
          class="px-3.5 py-1.5 rounded font-label-md text-label-md transition-all"
          :class="
            selectedPeriod === p
              ? 'bg-primary-container text-on-primary shadow-sm font-semibold'
              : 'text-on-surface-variant hover:text-on-surface hover:bg-surface-container-high'
          "
          @click="applyPeriod(p)"
        >
          {{ p }}
        </button>
      </div>
    </div>

    <!-- 2. FILTER TOOLBAR SECTION -->
    <form class="bg-surface-container-lowest rounded-xl p-5 md:p-6 shadow-sm space-y-3.5" @submit.prevent="loadReport">
      <div class="flex flex-col lg:flex-row lg:items-end justify-between gap-4">
        <div class="grid grid-cols-1 sm:grid-cols-2 gap-3.5 flex-1 max-w-xl">
          <div class="flex flex-col gap-1.5">
            <label class="font-label-sm text-label-sm uppercase tracking-wider text-outline font-semibold">Từ ngày</label>
            <input
              v-model="fromDate"
              required
              type="date"
              class="w-full px-3 py-2 bg-surface-container-lowest border border-[#e6e8df] text-on-surface font-body-md text-body-md rounded-lg focus:outline-none focus:ring-2 focus:ring-primary-container/20"
            />
          </div>

          <div class="flex flex-col gap-1.5">
            <label class="font-label-sm text-label-sm uppercase tracking-wider text-outline font-semibold">Đến trước ngày</label>
            <input
              v-model="toDate"
              required
              type="date"
              class="w-full px-3 py-2 bg-surface-container-lowest border border-[#e6e8df] text-on-surface font-body-md text-body-md rounded-lg focus:outline-none focus:ring-2 focus:ring-primary-container/20"
            />
          </div>
        </div>

        <div class="flex items-center gap-2.5 pt-2 lg:pt-0">
          <button
            class="flex-1 sm:flex-none flex items-center justify-center gap-2 px-5 py-2.5 rounded-lg bg-primary-container text-on-primary font-label-lg text-label-lg shadow hover:bg-primary transition-all disabled:opacity-50"
            type="submit"
            :disabled="busy"
          >
            <span class="material-symbols-outlined text-[18px]">search</span>
            <span>{{ busy ? 'Đang tải…' : 'Xem báo cáo' }}</span>
          </button>
          <button
            class="flex-1 sm:flex-none flex items-center justify-center gap-2 px-4 py-2.5 rounded-lg bg-surface-container-low hover:bg-surface-container text-on-surface font-label-lg text-label-lg transition-colors disabled:opacity-50"
            type="button"
            :disabled="!report || busy"
            @click="exportCsv"
          >
            <span class="material-symbols-outlined text-[18px] text-outline">download</span>
            <span>Tải CSV</span>
          </button>
        </div>
      </div>

      <p v-if="report?.meta" class="text-outline font-body-sm text-body-sm pt-1">
        Chốt dữ liệu lúc {{ new Date(report.meta.asOf).toLocaleString('vi-VN') }} · {{ report.meta.basis }}
      </p>
      <p v-if="report?.meta?.warnings?.length" class="p-2.5 rounded-lg bg-[#fcf1de] text-[#997139] text-xs">
        Lưu ý: {{ report.meta.warnings.map((w) => warningLabels[w] || w).join(' ') }} Giá vốn thiếu không được tự điền bằng 0.
      </p>
    </form>

    <p v-if="error" role="alert" class="p-3 rounded-lg bg-[#fbebea] text-[#a23d39] text-sm">{{ error }}</p>

    <template v-if="report">
      <!-- 3. STATS GRID -->
      <div class="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
        <div class="bg-surface-container-lowest rounded-xl p-5 shadow-sm flex flex-col justify-between">
          <span class="font-label-sm uppercase tracking-wider font-semibold text-outline">SỐ HÓA ĐƠN</span>
          <div class="font-currency-stat text-currency-stat text-on-surface font-bold tracking-tight mt-2">
            {{ totals.orders }}
          </div>
        </div>

        <div class="bg-surface-container-lowest rounded-xl p-5 shadow-sm flex flex-col justify-between">
          <span class="font-label-sm uppercase tracking-wider font-semibold text-outline">DOANH SỐ SAU GIẢM</span>
          <div class="font-currency-stat text-currency-stat text-on-surface font-bold tracking-tight mt-2">
            {{ money(totals.gross) }}
          </div>
        </div>

        <div class="bg-surface-container-lowest rounded-xl p-5 shadow-sm flex flex-col justify-between">
          <span class="font-label-sm uppercase tracking-wider font-semibold text-outline">ĐÃ HOÀN TIỀN</span>
          <div class="font-currency-stat text-currency-stat text-error font-bold tracking-tight mt-2">
            {{ money(totals.refunds) }}
          </div>
        </div>

        <div class="bg-surface-container-lowest rounded-xl p-5 shadow-sm flex flex-col justify-between">
          <span class="font-label-sm uppercase tracking-wider font-semibold text-primary-container">DOANH THU THUẦN</span>
          <div class="font-currency-stat text-currency-stat text-primary-container font-bold tracking-tight mt-2">
            {{ money(totals.net) }}
          </div>
        </div>
      </div>

      <!-- 4. CHART & COLLECTIONS -->
      <div class="grid grid-cols-1 lg:grid-cols-12 gap-6">
        <div class="lg:col-span-8 bg-surface-container-lowest rounded-xl p-6 shadow-sm flex flex-col justify-between">
          <div>
            <h2 class="font-headline-sm text-headline-sm text-on-surface font-semibold">Doanh thu thuần theo ngày</h2>
            <div class="relative bg-surface-container-low/40 rounded-xl p-5 pt-9 mt-4 flex items-end justify-between gap-3 min-h-[240px] overflow-x-auto">
              <div v-if="!report.daily.length" class="w-full text-center text-outline text-sm py-12">
                Chưa có hóa đơn đủ điều kiện trong kỳ này.
              </div>
              <div
                v-for="d in report.daily"
                :key="d.day"
                class="flex-1 min-w-[54px] flex flex-col items-center gap-2"
              >
                <span class="font-label-sm text-[10px] text-on-surface font-semibold whitespace-nowrap">{{ money(d.net) }}</span>
                <div
                  class="w-8 sm:w-11 rounded-t-md transition-all"
                  :class="Number(d.net) < 0 ? 'bg-error' : 'bg-primary-container'"
                  :style="{ height: Math.max(4, Math.round((Math.abs(Number(d.net || 0)) / maxDailyNet) * 140)) + 'px' }"
                ></div>
                <span class="font-label-sm text-[10px] text-outline">{{ String(d.day).slice(5) }}</span>
              </div>
            </div>
          </div>
        </div>

        <div class="lg:col-span-4 bg-surface-container-lowest rounded-xl p-5 shadow-sm space-y-3">
          <span class="font-label-sm uppercase tracking-wider text-outline font-semibold block">THU VÀ HOÀN THEO PHƯƠNG THỨC</span>
          <div v-if="!report.collections?.length" class="text-sm text-outline py-4">Chưa có phát sinh thu/hoàn trong kỳ.</div>
          <div
            v-for="c in report.collections"
            :key="c.method + c.kind"
            class="flex items-center justify-between p-3 rounded-lg bg-surface-container-low/60 text-sm"
          >
            <span class="font-medium text-on-surface">{{ labels[c.method] || c.method }} · {{ c.kind === 'collect' ? 'Thu' : 'Hoàn' }}</span>
            <span class="font-semibold" :class="c.kind === 'refund' ? 'text-error' : 'text-primary-container'">
              {{ money(c.amount) }}
            </span>
          </div>
        </div>
      </div>

      <!-- 5. DETAILED DATA TABLE -->
      <div class="bg-surface-container-lowest rounded-xl shadow-sm overflow-hidden">
        <div class="px-6 py-4 flex items-center justify-between">
          <h3 class="font-headline-sm text-headline-sm font-semibold text-on-surface">Chi tiết doanh thu theo ngày</h3>
        </div>
        <div class="overflow-x-auto">
          <table class="w-full text-left border-collapse">
            <thead>
              <tr class="bg-surface-container-low text-outline font-label-sm text-label-sm uppercase tracking-[1px]">
                <th class="py-3 px-4 font-semibold">Ngày kinh doanh</th>
                <th class="py-3 px-3 font-semibold text-center">Đơn thu đủ</th>
                <th class="py-3 px-4 font-semibold text-right">Trước giảm</th>
                <th class="py-3 px-4 font-semibold text-right">Giảm giá</th>
                <th class="py-3 px-4 font-semibold text-right">Sau giảm</th>
                <th class="py-3 px-4 font-semibold text-right">Hoàn tiền</th>
                <th class="py-3 px-4 font-semibold text-right">Thuần</th>
                <th class="py-3 px-4 font-semibold text-right">Đã thu</th>
                <th class="py-3 px-4 font-semibold text-right">Còn phải thu</th>
                <th class="py-3 px-4 font-semibold text-right">Giá vốn</th>
                <th class="py-3 px-4 font-semibold text-right">Lãi gộp</th>
              </tr>
            </thead>
            <tbody class="divide-y divide-surface-container font-body-md text-[13px] text-on-surface">
              <tr v-for="d in report.daily" :key="d.day" class="hover:bg-surface-container-low/50">
                <td class="py-3 px-4 font-semibold">{{ d.day }}</td>
                <td class="py-3 px-3 text-center">{{ d.orders }}</td>
                <td class="py-3 px-4 text-right">{{ money(d.gross) }}</td>
                <td class="py-3 px-4 text-right">{{ money(d.discounts) }}</td>
                <td class="py-3 px-4 text-right">{{ money(d.sales) }}</td>
                <td class="py-3 px-4 text-right text-error">{{ money(d.refunds) }}</td>
                <td class="py-3 px-4 text-right font-semibold text-primary-container">{{ money(d.net) }}</td>
                <td class="py-3 px-4 text-right">{{ money(d.collected) }}</td>
                <td class="py-3 px-4 text-right">{{ money(d.receivable) }}</td>
                <td class="py-3 px-4 text-right">{{ money(d.cost) }}</td>
                <td class="py-3 px-4 text-right font-semibold">{{ money(d.gross_profit) }}</td>
              </tr>
            </tbody>
          </table>
        </div>
      </div>
      <!-- 6. TOP 5 THỨC UỐNG BÁN CHẠY -->
      <div class="bg-surface-container-lowest rounded-xl border border-outline-variant/40 shadow-sm overflow-hidden">
        <div class="px-6 py-4 border-b border-outline-variant/40 flex items-center justify-between">
          <div>
            <h2 class="font-headline-sm text-headline-sm text-on-surface font-semibold">
              Top 5 thức uống bán chạy
            </h2>
            <p class="font-body-sm text-body-sm text-outline">
              Thống kê theo khoảng ngày đã chọn ({{ fromDate }} → {{ toDate }})
            </p>
          </div>
          <span class="px-2.5 py-1 rounded-full bg-surface-container-low text-primary-container font-label-sm font-semibold">
            Top 5
          </span>
        </div>
        <div v-if="!topDrinks.length" class="p-6 text-center text-outline text-sm">
          Chưa có dữ liệu thức uống bán chạy trong khoảng thời gian này.
        </div>
        <div v-else class="divide-y divide-surface-container">
          <div
            v-for="(item, idx) in topDrinks"
            :key="item.item_id || item.name || idx"
            class="px-6 py-3.5 flex items-center justify-between gap-4 hover:bg-surface-container-low/40 transition-colors"
          >
            <div class="flex items-center gap-3.5 min-w-0">
              <span
                class="w-7 h-7 rounded-lg flex items-center justify-center font-bold text-xs shrink-0"
                :class="idx === 0 ? 'bg-[#294b3d] text-white' : 'bg-[#e9ede0] text-[#294b3d]'"
              >
                {{ idx + 1 }}
              </span>
              <div class="min-w-0">
                <p class="font-semibold text-[14px] text-on-surface truncate">
                  {{ item.item_name || item.name }}
                </p>
                <p class="text-[12px] text-outline">
                  Đã bán: <strong class="text-on-surface">{{ item.total_quantity ?? item.qty_sold ?? item.quantity ?? 0 }}</strong> ly
                </p>
              </div>
            </div>
            <div class="text-right shrink-0">
              <span class="font-semibold text-[14px] text-primary-container">
                {{ money(item.total_revenue ?? item.revenue ?? item.total ?? 0) }}
              </span>
            </div>
          </div>
        </div>
      </div>
    </template>
  </div>
</template>
