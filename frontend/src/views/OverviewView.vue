<script setup>
import { ref, computed, onMounted } from 'vue'
import { api, command, requestId } from '@/api/client'
import { session } from '@/services/session'
import { workspace, money, labels, capabilities } from '@/services/workspace'

const orders = ref([])
const shifts = ref([])
const loading = ref(true)
const error = ref('')

const showCashModal = ref(false)
const openingCash = ref('500000')
const cashBusy = ref(false)
const cashError = ref('')
const cashSuccess = ref('')

const staffName = computed(() => session.user?.fullName || session.user?.username || 'Nhân viên')
const activeBranchName = computed(() => workspace.branches.find((b) => b.id === workspace.branch)?.name || 'Chi nhánh')

const openShift = computed(() => shifts.value.find((s) => s.status === 'open'))

const stats = computed(() => {
  const totalOrders = orders.value.length
  const totalRevenue = orders.value.reduce((sum, o) => sum + Number(o.paid_total || 0), 0)
  const servingCount = orders.value.filter((o) => ['draft', 'confirmed', 'partially_paid'].includes(o.status)).length
  const avgOrder = totalOrders ? Math.round(totalRevenue / totalOrders) : 0
  const expectedCash = openShift.value ? Number(openShift.value.expected_cash || 0) : 0
  return {
    totalOrders,
    totalRevenue,
    servingCount,
    avgOrder,
    expectedCash,
  }
})

const recentOrders = computed(() => orders.value.slice(0, 8))

function statusBadgeClass(status) {
  if (['paid', 'handed_over'].includes(status)) return 'bg-[#dcfce7] text-[#15803d]'
  if (['confirmed', 'partially_paid', 'in_progress'].includes(status)) return 'bg-[#e0f2fe] text-[#0369a1]'
  if (['cancelled', 'canceled', 'refunded'].includes(status)) return 'bg-[#fee2e2] text-[#b91c1c]'
  return 'bg-[#fef3c7] text-[#b45309]'
}

function channelLabel(order) {
  if (order.table_code) return `Tại bàn (${order.table_code})`
  if (order.channel === 'takeaway') return 'Mang đi'
  if (order.channel === 'delivery') return 'Giao hàng'
  return 'Tại quầy'
}

async function loadData() {
  if (!workspace.branch) {
    loading.value = false
    return
  }
  loading.value = true
  error.value = ''
  try {
    const [ordersRes, shiftsRes] = await Promise.all([
      api('/api/v1/operations/orders?branch=' + encodeURIComponent(workspace.branch)),
      api('/api/v1/operations/shifts?branch=' + encodeURIComponent(workspace.branch)).catch(() => []),
    ])
    orders.value = ordersRes
    shifts.value = shiftsRes
  } catch (e) {
    error.value = e.message || 'Không tải được dữ liệu tổng quan.'
  } finally {
    loading.value = false
  }
}

async function submitOpenShift() {
  if (!workspace.branch) return
  cashBusy.value = true
  cashError.value = ''
  cashSuccess.value = ''
  try {
    await command('/shifts', {
      branchId: workspace.branch,
      openingCash: String(openingCash.value || '0'),
      requestId: requestId(),
    })
    cashSuccess.value = 'Đã mở ca và ghi nhận số dư đầu ca lên hệ thống.'
    showCashModal.value = false
    await loadData()
    await capabilities()
  } catch (e) {
    cashError.value = e.message || 'Không mở được ca làm việc.'
  } finally {
    cashBusy.value = false
  }
}

onMounted(loadData)
</script>

<template>
  <div class="max-w-[1440px] mx-auto p-6 lg:p-8 w-full flex flex-col">
    <!-- Top Welcome Banner -->
    <section class="relative overflow-hidden rounded-[16px] min-h-[213px] p-[32px_36px] bg-[#e9ede0] shadow-sm flex flex-col md:flex-row items-start md:items-center justify-between gap-6 border border-[#dbe2d0]">
      <div class="absolute -right-12 -bottom-24 w-96 h-96 rounded-full bg-[#dfe5d4] opacity-50 blur-2xl pointer-events-none"></div>
      <div class="absolute left-1/2 -top-16 w-64 h-64 rounded-full bg-[#f4f7ee] opacity-60 blur-3xl pointer-events-none"></div>

      <div class="relative z-10 flex flex-col max-w-[580px]">
        <div class="flex items-center gap-2">
          <span class="inline-block w-2 h-2 rounded-full bg-[#294b3d] animate-pulse"></span>
          <span class="text-[10px] font-bold uppercase tracking-[1.8px] text-[#5f6f57]">
            {{ activeBranchName.toUpperCase() }} · {{ openShift ? 'CA ĐANG MỞ' : 'CHƯA MỞ CA' }}
          </span>
        </div>
        <h1 class="font-headline-lg text-[27px] font-bold text-[#294b3d] mt-2 mb-1.5 leading-snug font-serif">
          Chào {{ staffName }}.
        </h1>
        <p class="font-body-md text-[13px] text-[#6b7762] leading-relaxed max-w-[520px]">
          Dữ liệu tổng quan lấy trực tiếp từ máy chủ PolyCafe ({{ orders.length }} đơn gần nhất của chi nhánh).
        </p>
        <div class="flex flex-wrap items-center gap-3 mt-[22px]">
          <RouterLink
            to="/app/pos"
            class="inline-flex items-center gap-2 bg-[#294b3d] text-[#ffffff] text-[12px] font-semibold rounded-[9px] px-[22px] py-[11px] hover:bg-[#1f382e] transition-all transform active:scale-95 shadow-[0_4px_12px_rgba(41,75,61,0.18)]"
          >
            <span>Đến quầy bán hàng</span>
            <span class="material-symbols-outlined text-[16px]">arrow_forward</span>
          </RouterLink>
          <button
            class="inline-flex items-center gap-1.5 bg-white/70 backdrop-blur-sm text-[#2f382f] text-[12px] font-semibold rounded-[9px] px-[18px] py-[11px] hover:bg-white transition-colors border border-[#ced7c3]"
            type="button"
            @click="showCashModal = true"
          >
            <span class="material-symbols-outlined text-[16px] text-[#5f6f57]">payments</span>
            <span>{{ openShift ? 'Mở thêm ca / Kiểm đếm' : 'Mở ca & nhập tiền đầu ca' }}</span>
          </button>
          <button
            class="inline-flex items-center gap-1.5 bg-white/70 backdrop-blur-sm text-[#2f382f] text-[12px] font-semibold rounded-[9px] px-[14px] py-[11px] hover:bg-white transition-colors border border-[#ced7c3]"
            type="button"
            :disabled="loading"
            @click="loadData"
          >
            <span class="material-symbols-outlined text-[16px] text-[#5f6f57]">refresh</span>
            <span>Làm mới</span>
          </button>
        </div>
      </div>

      <div class="relative z-10 flex flex-row md:flex-col items-center md:items-end justify-between self-stretch md:self-auto gap-4">
        <div class="flex items-center gap-2 bg-white/75 backdrop-blur-sm px-3.5 py-1.5 rounded-full shadow-sm border border-[#ced7c3]">
          <span class="w-2 h-2 rounded-full" :class="openShift ? 'bg-[#2e7d32]' : 'bg-[#e3b674]'"></span>
          <span class="text-[11px] font-semibold text-[#294b3d] tracking-wide">
            {{ openShift ? `Ca của ${openShift.operator_name}` : 'Chưa có ca mở' }}
          </span>
        </div>
        <div class="flex items-center gap-4 pr-2">
          <div class="flex flex-col text-right">
            <span class="font-serif italic text-[26px] text-[#788a6d] opacity-85 leading-none select-none">good coffee.</span>
            <span class="text-[10px] uppercase font-semibold tracking-widest text-[#8a9980] mt-1">PolyCafe Workspace</span>
          </div>
          <div class="relative w-[54px] h-[54px] rounded-2xl bg-[#dfe5d4]/70 flex items-center justify-center text-[#294b3d] shadow-sm">
            <svg class="w-7 h-7 text-[#294b3d]" fill="none" stroke="currentColor" stroke-linecap="round" stroke-linejoin="round" stroke-width="1.8" viewBox="0 0 24 24">
              <path d="M18 8h1a4 4 0 0 1 0 8h-1"></path>
              <path d="M2 8h16v9a4 4 0 0 1-4 4H6a4 4 0 0 1-4-4V8z"></path>
              <line x1="6" x2="6" y1="1" y2="4"></line>
              <line x1="10" x2="10" y1="1" y2="4"></line>
              <line x1="14" x2="14" y1="1" y2="4"></line>
            </svg>
            <span class="absolute -top-1 -right-1 w-3.5 h-3.5 bg-[#e3b674] rounded-full border-2 border-[#e9ede0]"></span>
          </div>
        </div>
      </div>
    </section>

    <p v-if="error" role="alert" class="mt-4 p-3 rounded-lg bg-[#fbebea] text-[#a23d39] text-sm">{{ error }}</p>
    <p v-if="cashSuccess" role="status" class="mt-4 p-3 rounded-lg bg-[#e8f5e9] text-[#2e7d32] text-sm">{{ cashSuccess }}</p>

    <!-- 4-Column Stats Grid -->
    <section class="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-[18px] mt-[24px]">
      <div class="bg-[#ffffff] rounded-[12px] p-[20px_22px] shadow-[0_4px_20px_rgba(41,75,61,0.04)] border border-[#e6e8df]">
        <div class="flex items-center justify-between">
          <span class="text-[11px] font-semibold uppercase tracking-[0.8px] text-[#7a8076]">ĐÃ THU (100 ĐƠN GẦN NHẤT)</span>
          <span class="material-symbols-outlined text-[18px] text-[#2e7d32]">trending_up</span>
        </div>
        <div class="font-currency-stat text-[27px] font-semibold text-[#294b3d] tracking-[-0.5px] mt-[10px] mb-[6px]">
          {{ money(stats.totalRevenue) }}
        </div>
        <div class="text-[10px] text-[#7a8076]">Tổng tiền đã thu trên các đơn đã tải</div>
      </div>

      <div class="bg-[#ffffff] rounded-[12px] p-[20px_22px] shadow-[0_4px_20px_rgba(41,75,61,0.04)] border border-[#e6e8df]">
        <div class="flex items-center justify-between">
          <span class="text-[11px] font-semibold uppercase tracking-[0.8px] text-[#7a8076]">ĐƠN ĐÃ TẢI</span>
          <span class="material-symbols-outlined text-[18px] text-[#d97706]">local_cafe</span>
        </div>
        <div class="font-currency-stat text-[27px] font-semibold text-[#2f382f] tracking-[-0.5px] mt-[10px] mb-[6px]">
          {{ stats.totalOrders }} đơn
        </div>
        <div class="flex items-center gap-1.5 text-[10px] font-medium text-[#d97706]">
          <span class="w-1.5 h-1.5 rounded-full bg-[#d97706]"></span>
          <span>{{ stats.servingCount }} đơn đang xử lý / chờ xác nhận</span>
        </div>
      </div>

      <div class="bg-[#ffffff] rounded-[12px] p-[20px_22px] shadow-[0_4px_20px_rgba(41,75,61,0.04)] border border-[#e6e8df]">
        <div class="flex items-center justify-between">
          <span class="text-[11px] font-semibold uppercase tracking-[0.8px] text-[#7a8076]">GIÁ TRỊ TRUNG BÌNH</span>
          <span class="material-symbols-outlined text-[18px] text-[#7a8076]">receipt</span>
        </div>
        <div class="font-currency-stat text-[27px] font-semibold text-[#2f382f] tracking-[-0.5px] mt-[10px] mb-[6px]">
          {{ money(stats.avgOrder) }}
        </div>
        <div class="text-[10px] text-[#7a8076]">Tính theo các đơn đã tải</div>
      </div>

      <div class="bg-[#ffffff] rounded-[12px] p-[20px_22px] shadow-[0_4px_20px_rgba(41,75,61,0.04)] border border-[#e6e8df]">
        <div class="flex items-center justify-between">
          <span class="text-[11px] font-semibold uppercase tracking-[0.8px] text-[#7a8076]">TIỀN KÉT KỲ VỌNG</span>
          <span class="material-symbols-outlined text-[18px] text-[#294b3d]">lock_clock</span>
        </div>
        <div class="font-currency-stat text-[27px] font-semibold text-[#2f382f] tracking-[-0.5px] mt-[10px] mb-[6px]">
          {{ openShift ? money(stats.expectedCash) : 'Chưa mở ca' }}
        </div>
        <div class="text-[10px] text-[#294b3d] font-semibold">
          {{ openShift ? `Đầu ca: ${money(openShift.opening_cash)}` : 'Mở ca để bắt đầu tính két' }}
        </div>
      </div>
    </section>

    <!-- Main Operational Section -->
    <section class="grid grid-cols-1 lg:grid-cols-[1.7fr_1fr] gap-[20px] mt-[24px]">
      <!-- LEFT PANEL: Đơn vừa ghi nhận -->
      <div class="bg-[#ffffff] rounded-[14px] overflow-hidden shadow-[0_4px_20px_rgba(41,75,61,0.04)] flex flex-col border border-[#e6e8df]">
        <div class="flex items-center justify-between p-[18px_22px] bg-white border-b border-[#f0f2eb]">
          <div class="flex items-center gap-3">
            <h2 class="text-[16px] font-bold text-[#2f382f] leading-none">Đơn vừa ghi nhận</h2>
            <span class="inline-flex items-center gap-1.5 px-2.5 py-0.5 rounded-full bg-[#e9ede0] text-[#294b3d] text-[10px] font-semibold">
              Dữ liệu server
            </span>
          </div>
          <RouterLink
            to="/app/orders"
            class="inline-flex items-center gap-1 text-[12px] font-semibold text-[#294b3d] hover:underline"
          >
            <span>Xem tất cả {{ orders.length }} đơn</span>
            <span class="material-symbols-outlined text-[15px]">arrow_forward</span>
          </RouterLink>
        </div>

        <div v-if="loading" class="p-8 text-center text-[#7a8076] text-sm">Đang tải đơn hàng từ server…</div>
        <div v-else-if="!recentOrders.length" class="p-8 text-center text-[#7a8076] text-sm">
          Chưa có đơn hàng nào tại chi nhánh này.
        </div>
        <div v-else class="w-full overflow-x-auto">
          <table class="w-full text-left border-collapse">
            <thead>
              <tr class="bg-[#f7f8f3] text-[11px] font-bold uppercase tracking-[0.6px] text-[#7a8076] border-b border-[#ebeee4]">
                <th class="py-3 px-4 font-semibold">Mã đơn</th>
                <th class="py-3 px-3 font-semibold">Kênh / Bàn</th>
                <th class="py-3 px-4 font-semibold text-right">Phải thu</th>
                <th class="py-3 px-4 font-semibold text-right">Đã thu</th>
                <th class="py-3 px-4 font-semibold text-center">Trạng thái</th>
              </tr>
            </thead>
            <tbody class="divide-y divide-[#f2f4ec] text-[13px] text-[#2f382f]">
              <tr v-for="order in recentOrders" :key="order.id" class="hover:bg-[#fafbf7] transition-colors">
                <td class="py-3.5 px-4 font-semibold text-[#294b3d] font-mono text-[12px]">
                  <RouterLink :to="'/app/orders?id=' + order.id" class="hover:underline">
                    {{ order.invoice_no }}
                  </RouterLink>
                </td>
                <td class="py-3.5 px-3 text-[#2f382f]">{{ channelLabel(order) }}</td>
                <td class="py-3.5 px-4 font-semibold text-right text-[#294b3d]">{{ money(order.total) }}</td>
                <td class="py-3.5 px-4 text-right text-[#7a8076]">{{ money(order.paid_total) }}</td>
                <td class="py-3.5 px-4 text-center">
                  <span class="inline-flex items-center px-2.5 py-0.5 rounded-full text-[11px] font-semibold" :class="statusBadgeClass(order.status)">
                    {{ labels[order.status] || order.status }}
                  </span>
                </td>
              </tr>
            </tbody>
          </table>
        </div>
      </div>

      <!-- RIGHT PANEL: Đi nhanh đến -->
      <div class="bg-[#ffffff] rounded-[14px] p-[22px] shadow-[0_4px_20px_rgba(41,75,61,0.04)] flex flex-col gap-[16px] border border-[#e6e8df]">
        <div>
          <h2 class="text-[16px] font-bold text-[#2f382f] leading-tight">Đi nhanh đến</h2>
          <p class="text-[11px] text-[#7a8076] mt-0.5">Lối tắt thao tác nhanh trong ca</p>
        </div>

        <div class="flex flex-col gap-2">
          <RouterLink
            to="/app/pos"
            class="group flex items-center justify-between p-2.5 rounded-[10px] hover:bg-[#fafbf7] transition-all border border-[#f0f2ec]"
          >
            <div class="flex items-center gap-3">
              <div class="w-[28px] h-[28px] rounded-[8px] bg-[#294b3d] text-white flex items-center justify-center text-[12px] font-bold shrink-0">01</div>
              <div>
                <span class="text-[13px] font-semibold text-[#2f382f] block">Mở quầy POS bán hàng</span>
                <span class="text-[11px] text-[#7a8076]">Chọn món, kiểm tra giá server &amp; tạo đơn</span>
              </div>
            </div>
            <span class="material-symbols-outlined text-[18px] text-[#7a8076]">chevron_right</span>
          </RouterLink>

          <RouterLink
            to="/app/orders"
            class="group flex items-center justify-between p-2.5 rounded-[10px] hover:bg-[#fafbf7] transition-all border border-[#f0f2ec]"
          >
            <div class="flex items-center gap-3">
              <div class="w-[28px] h-[28px] rounded-[8px] bg-[#e9ede0] text-[#294b3d] flex items-center justify-center text-[12px] font-bold shrink-0">02</div>
              <div>
                <span class="text-[13px] font-semibold text-[#2f382f] block">Đơn hàng &amp; Xác nhận quầy</span>
                <span class="text-[11px] text-[#7a8076]">Xác nhận đơn, pha chế KDS &amp; thu tiền</span>
              </div>
            </div>
            <span class="material-symbols-outlined text-[18px] text-[#7a8076]">chevron_right</span>
          </RouterLink>

          <RouterLink
            to="/app/shifts"
            class="group flex items-center justify-between p-2.5 rounded-[10px] hover:bg-[#fafbf7] transition-all border border-[#f0f2ec]"
          >
            <div class="flex items-center gap-3">
              <div class="w-[28px] h-[28px] rounded-[8px] bg-[#e9ede0] text-[#294b3d] flex items-center justify-center text-[12px] font-bold shrink-0">03</div>
              <div>
                <span class="text-[13px] font-semibold text-[#2f382f] block">Ca làm &amp; Kiểm đếm tiền</span>
                <span class="text-[11px] text-[#7a8076]">Mở ca, đóng ca và đối soát két tiền</span>
              </div>
            </div>
            <span class="material-symbols-outlined text-[18px] text-[#7a8076]">chevron_right</span>
          </RouterLink>

          <RouterLink
            to="/app/reports"
            class="group flex items-center justify-between p-2.5 rounded-[10px] hover:bg-[#fafbf7] transition-all border border-[#f0f2ec]"
          >
            <div class="flex items-center gap-3">
              <div class="w-[28px] h-[28px] rounded-[8px] bg-[#e9ede0] text-[#294b3d] flex items-center justify-center text-[12px] font-bold shrink-0">04</div>
              <div>
                <span class="text-[13px] font-semibold text-[#2f382f] block">Báo cáo doanh thu</span>
                <span class="text-[11px] text-[#7a8076]">Doanh thu thuần, hoàn tiền &amp; xuất CSV</span>
              </div>
            </div>
            <span class="material-symbols-outlined text-[18px] text-[#7a8076]">chevron_right</span>
          </RouterLink>
        </div>
      </div>
    </section>

    <!-- Open Shift / Cash Drawer Modal -->
    <div
      v-if="showCashModal"
      class="fixed inset-0 z-50 bg-[#151e16]/40 backdrop-blur-sm flex items-center justify-center p-4"
      @click.self="showCashModal = false"
    >
      <div class="bg-white rounded-[16px] w-full max-w-[480px] p-6 shadow-2xl border border-[#dbe2d0]">
        <div class="flex items-center justify-between pb-3 border-b border-[#f0f2eb]">
          <div class="flex items-center gap-2">
            <span class="material-symbols-outlined text-[#294b3d]">account_balance_wallet</span>
            <h3 class="font-bold text-[16px] text-[#2f382f]">Mở ca &amp; Nhập tiền mặt đầu ca</h3>
          </div>
          <button type="button" class="text-[#7a8076] hover:text-[#2f382f] p-1 rounded-md" @click="showCashModal = false">
            <span class="material-symbols-outlined text-[20px]">close</span>
          </button>
        </div>

        <form class="py-4 space-y-3" @submit.prevent="submitOpenShift">
          <p v-if="cashError" class="p-2.5 rounded-lg bg-[#fbebea] text-[#a23d39] text-xs">{{ cashError }}</p>
          <div>
            <label class="block text-[12px] font-semibold text-[#2f382f] mb-1">Số tiền mặt đầu ca (VND)</label>
            <input
              v-model="openingCash"
              type="number"
              min="0"
              step="1"
              required
              class="w-full h-10 px-3 rounded-lg border border-[#e6e8df] text-[14px] font-semibold text-[#294b3d] focus:outline-none focus:border-[#294b3d]"
            />
          </div>
          <div class="flex items-center justify-end gap-2 pt-3 border-t border-[#f0f2eb]">
            <button
              type="button"
              class="px-4 py-2 text-[12px] font-semibold text-[#7a8076] hover:bg-[#f2f4ec] rounded-lg"
              @click="showCashModal = false"
            >
              Đóng
            </button>
            <button
              type="submit"
              :disabled="cashBusy"
              class="px-5 py-2 text-[12px] font-semibold text-white bg-[#294b3d] hover:bg-[#1f382e] rounded-lg shadow-sm disabled:opacity-50"
            >
              {{ cashBusy ? 'Đang ghi nhận…' : 'Mở ca của tôi' }}
            </button>
          </div>
        </form>
      </div>
    </div>
  </div>
</template>
