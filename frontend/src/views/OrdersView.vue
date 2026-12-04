<script setup>
import { ref, computed, onMounted, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { api, command, requestId } from '@/api/client'
import { workspace, money, labels, can } from '@/services/workspace'
import PaginationBar from '@/components/PaginationBar.vue'

const route = useRoute()
const router = useRouter()

const orders = ref([])
const page = ref(1)
const pageSize = 10
const pagedOrders = computed(() => orders.value.slice((page.value - 1) * pageSize, page.value * pageSize))
const detail = ref(null)
const pagers = ref([])
const loading = ref(true)
const busy = ref(false)
const error = ref('')
const message = ref('')

const amount = ref('')
const method = ref('cash')
const reference = ref('')
const note = ref('')
const receiver = ref('Khách tại quầy')
const pager = ref('')
const refundPayment = ref('')
const refundAmount = ref('')
const reason = ref('')

const keys = new Map()

function channelLabel(order) {
  if (order.table_code) return `Tại bàn (${order.table_code})`
  return labels[order.channel] || order.channel || 'Tại quầy'
}

function statusBadgeClass(status) {
  if (['paid', 'handed_over', 'succeeded', 'approved'].includes(status)) return 'bg-[#dcfce7] text-[#15803d]'
  if (['confirmed', 'partially_paid', 'in_progress', 'ready'].includes(status)) return 'bg-[#e0f2fe] text-[#0369a1]'
  if (['cancelled', 'canceled', 'refunded', 'rejected'].includes(status)) return 'bg-[#fee2e2] text-[#b91c1c]'
  return 'bg-[#fef3c7] text-[#b45309]'
}

async function refresh() {
  if (!workspace.branch) {
    loading.value = false
    return
  }
  loading.value = true
  error.value = ''
  try {
    orders.value = await api('/api/v1/operations/orders?branch=' + encodeURIComponent(workspace.branch))
    if (route.query.id) {
      detail.value = await api('/api/v1/operations/orders/' + encodeURIComponent(route.query.id))
      amount.value = String(Math.max(0, Number(detail.value.invoice.total) - Number(detail.value.invoice.paid_total)))
      pagers.value = await api('/api/v1/operations/references/pagers?branch=' + encodeURIComponent(workspace.branch)).catch(() => [])
    } else {
      detail.value = null
    }
  } catch (e) {
    error.value = e.message || 'Không tải được danh sách đơn hàng.'
  } finally {
    loading.value = false
  }
}

async function run(path, data = {}) {
  busy.value = true
  error.value = ''
  message.value = ''
  const fingerprint = path + JSON.stringify(data)
  if (!keys.has(fingerprint)) keys.set(fingerprint, requestId())
  try {
    await command(path, { ...data, requestId: keys.get(fingerprint) })
    keys.delete(fingerprint)
    message.value = 'Hệ thống đã ghi nhận thao tác.'
    await refresh()
  } catch (e) {
    error.value = e.message || 'Không thực hiện được thao tác.'
  } finally {
    busy.value = false
  }
}

function selectOrder(order) {
  router.push('/app/orders?id=' + encodeURIComponent(order.id))
}

function printOrder() {
  window.print()
}

watch(() => route.query.id, () => {
  refresh()
})

onMounted(refresh)
</script>

<template>
  <div class="max-w-[1440px] mx-auto p-6 lg:p-8 w-full flex flex-col gap-6">
    <!-- Header -->
    <div class="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
      <div>
        <h1 class="font-headline-lg text-[26px] font-bold text-[#294b3d] font-serif leading-tight">
          Đơn hàng &amp; Hóa đơn
        </h1>
        <p class="text-[13px] text-[#7a8076] mt-1">
          Theo dõi, xử lý chế biến và thanh toán đơn hàng. Mọi chuyển trạng thái đều được kiểm tra hợp lệ tự động.
        </p>
      </div>
      <div class="flex items-center gap-2.5">
        <button
          type="button"
          :disabled="loading || busy"
          class="inline-flex items-center gap-1.5 px-4 py-2.5 rounded-[9px] bg-white border border-[#ced7c3] text-[#2f382f] text-[12px] font-semibold hover:bg-[#fafbf7] transition-colors disabled:opacity-50"
          @click="refresh"
        >
          <span class="material-symbols-outlined text-[16px]">refresh</span>
          <span>Tải lại dữ liệu</span>
        </button>
        <RouterLink
          to="/app/pos"
          class="inline-flex items-center gap-1.5 px-4 py-2.5 rounded-[9px] bg-[#294b3d] text-white text-[12px] font-semibold hover:bg-[#1f382e] transition-colors shadow-sm"
        >
          <span class="material-symbols-outlined text-[16px]">add</span>
          <span>Tạo đơn mới</span>
        </RouterLink>
      </div>
    </div>

    <p v-if="error" role="alert" class="p-3.5 rounded-xl bg-[#fbebea] border border-[#f5c6c4] text-[#a23d39] text-[13px]">
      {{ error }}
    </p>
    <p v-if="message" role="status" class="p-3.5 rounded-xl bg-[#e8f5e9] border border-[#c8e6c9] text-[#2e7d32] text-[13px]">
      {{ message }}
    </p>

    <div class="grid grid-cols-1 lg:grid-cols-12 gap-6 items-start">
      <!-- Left: Orders Table -->
      <div class="bg-white rounded-[14px] border border-[#e6e8df] shadow-[0_4px_20px_rgba(41,75,61,0.04)] overflow-hidden" :class="detail ? 'lg:col-span-5' : 'lg:col-span-12'">
        <div class="px-5 py-4 border-b border-[#f0f2eb] flex items-center justify-between">
          <h2 class="text-[15px] font-bold text-[#2f382f]">Danh sách đơn ({{ orders.length }})</h2>
          <span class="text-[11px] text-[#7a8076]">Chọn đơn để xem chi tiết &amp; xử lý</span>
        </div>

        <div v-if="loading && !orders.length" class="p-8 text-center text-[13px] text-[#7a8076]">
          Đang tải danh sách đơn hàng…
        </div>
        <div v-else-if="!orders.length" class="p-8 text-center text-[13px] text-[#7a8076]">
          Chưa có đơn hàng nào tại chi nhánh này.
        </div>
        <div v-else class="overflow-x-auto">
          <table class="w-full text-left border-collapse">
            <thead>
              <tr class="bg-[#f7f8f3] text-[11px] font-bold uppercase tracking-[0.6px] text-[#7a8076] border-b border-[#ebeee4]">
                <th class="py-3 px-4">Mã đơn</th>
                <th class="py-3 px-3">Kênh / Bàn</th>
                <th class="py-3 px-3 text-center">Trạng thái</th>
                <th class="py-3 px-4 text-right">Phải thu</th>
                <th class="py-3 px-4 text-right">Đã thu</th>
                <th class="py-3 px-4 text-right"></th>
              </tr>
            </thead>
            <tbody class="divide-y divide-[#f2f4ec] text-[13px] text-[#2f382f]">
              <tr
                v-for="o in pagedOrders"
                :key="o.id"
                class="hover:bg-[#fafbf7] transition-colors cursor-pointer"
                :class="detail?.invoice?.id === o.id ? 'bg-[#f2f6ee]' : ''"
                @click="selectOrder(o)"
              >
                <td class="py-3 px-4 font-mono font-semibold text-[12px] text-[#294b3d]">{{ o.invoice_no }}</td>
                <td class="py-3 px-3 text-[12px]">{{ channelLabel(o) }}</td>
                <td class="py-3 px-3 text-center">
                  <span class="inline-flex items-center px-2.5 py-0.5 rounded-full text-[11px] font-semibold" :class="statusBadgeClass(o.status)">
                    {{ labels[o.status] || o.status }}
                  </span>
                </td>
                <td class="py-3 px-4 text-right font-semibold text-[#294b3d]">{{ money(o.total) }}</td>
                <td class="py-3 px-4 text-right text-[#7a8076]">{{ money(o.paid_total) }}</td>
                <td class="py-3 px-4 text-right">
                  <button
                    type="button"
                    class="px-3 py-1 rounded-lg bg-[#e9ede0] text-[#294b3d] text-[11px] font-semibold hover:bg-[#dce3cf] transition-colors"
                    @click.stop="selectOrder(o)"
                  >
                    Mở
                  </button>
                </td>
              </tr>
            </tbody>
          </table>
        </div>
        <PaginationBar v-model:page="page" :page-size="pageSize" :total="orders.length" />
      </div>

      <!-- Right: Order Detail -->
      <fieldset v-if="detail" :disabled="busy" class="lg:col-span-7 flex flex-col gap-5">
        <!-- Invoice Summary Card -->
        <section class="bg-white rounded-[14px] border border-[#e6e8df] p-5 shadow-[0_4px_20px_rgba(41,75,61,0.04)] flex flex-col gap-4">
          <div class="flex flex-wrap items-start justify-between gap-3 pb-3 border-b border-[#f0f2eb]">
            <div>
              <div class="flex items-center gap-2.5">
                <h2 class="text-[18px] font-bold text-[#294b3d] font-mono">{{ detail.invoice.invoice_no }}</h2>
                <span class="inline-flex items-center px-2.5 py-0.5 rounded-full text-[11px] font-semibold" :class="statusBadgeClass(detail.invoice.status)">
                  {{ labels[detail.invoice.status] || detail.invoice.status }}
                </span>
              </div>
              <p class="text-[12px] text-[#7a8076] mt-1">
                Phải thu <strong class="text-[#2f382f]">{{ money(detail.invoice.total) }}</strong> ·
                Đã thu <strong class="text-[#2e7d32]">{{ money(detail.invoice.paid_total) }}</strong> ·
                Đã hoàn <strong class="text-[#b91c1c]">{{ money(detail.refunded) }}</strong>
              </p>
              <p class="text-[12px] text-[#7a8076] mt-0.5">
                Nhân viên tạo: <strong class="text-[#2f382f]">{{ detail.invoice.staff_name || detail.invoice.staff_username || '—' }}</strong> ·
                Ngày tạo: <strong class="text-[#2f382f]">{{ detail.invoice.created_at ? new Date(detail.invoice.created_at).toLocaleString('vi-VN') : '—' }}</strong>
              </p>
            </div>
            <button
              type="button"
              class="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg border border-[#e6e8df] text-[12px] font-semibold text-[#2f382f] hover:bg-[#fafbf7]"
              @click="printOrder"
            >
              <span class="material-symbols-outlined text-[16px]">print</span>
              <span>In đơn</span>
            </button>
          </div>

          <p v-if="detail.quoteWarning" class="p-3 rounded-lg bg-[#fbebea] text-[#a23d39] text-[12px]">
            {{ detail.quoteWarning }}
          </p>

          <div v-if="detail.invoice.status === 'draft'" class="p-3.5 rounded-xl bg-[#f7f8f3] border border-[#ebeee4] text-[13px] text-[#2f382f]">
            Giá hiện tại để xác nhận: <strong class="text-[#294b3d]">{{ money(detail.quotedTotal) }}</strong>. Xác nhận sẽ giữ nguyên liệu, chuyển món đến quầy và tạo ticket.
          </div>

          <div class="flex flex-col sm:flex-row gap-3 items-end">
            <div class="flex-1 w-full">
              <label class="block text-[11px] font-semibold text-[#7a8076] mb-1">Lý do xử lý / từ chối</label>
              <input
                v-model="reason"
                maxlength="300"
                placeholder="Nhập lý do nếu từ chối, hủy món hoặc mở lại ticket…"
                class="w-full h-9 px-3 rounded-lg border border-[#e6e8df] text-[13px] focus:outline-none focus:border-[#294b3d]"
              />
            </div>
            <div v-if="detail.invoice.status === 'draft' && can('order.confirm')" class="flex items-center gap-2 shrink-0">
              <button
                type="button"
                :disabled="!!detail.quoteWarning"
                class="px-4 py-2 rounded-lg bg-[#294b3d] text-white text-[12px] font-semibold hover:bg-[#1f382e] disabled:opacity-50"
                @click="run('/orders/' + detail.invoice.id + '/confirm', { expectedTotal: detail.quotedTotal })"
              >
                Xác nhận giá &amp; chuyển quầy
              </button>
              <button
                type="button"
                :disabled="!reason.trim()"
                class="px-4 py-2 rounded-lg bg-[#fee2e2] text-[#b91c1c] text-[12px] font-semibold hover:bg-[#fecaca] disabled:opacity-50"
                @click="run('/orders/' + detail.invoice.id + '/reject', { reason })"
              >
                Từ chối đơn
              </button>
            </div>
          </div>
        </section>

        <!-- KDS Lines Card -->
        <section class="bg-white rounded-[14px] border border-[#e6e8df] p-5 shadow-[0_4px_20px_rgba(41,75,61,0.04)] flex flex-col gap-3">
          <h3 class="text-[15px] font-bold text-[#2f382f]">Chế biến &amp; bàn giao từng món</h3>
          <div class="divide-y divide-[#f2f4ec]">
            <div v-for="l in detail.lines" :key="l.id" class="py-3 first:pt-0 last:pb-0 flex flex-col gap-2">
              <div class="flex flex-wrap items-center justify-between gap-2">
                <div>
                  <span class="font-semibold text-[14px] text-[#2f382f]">{{ l.item_name }} × {{ l.quantity }}</span>
                  <span class="text-[12px] text-[#7a8076] ml-2">{{ money(l.unit_price) }}</span>
                </div>
                <span class="inline-flex items-center px-2 py-0.5 rounded-full text-[11px] font-semibold" :class="statusBadgeClass(l.status)">
                  {{ labels[l.status] || l.status }}
                </span>
              </div>
              <p class="text-[12px] text-[#7a8076]">
                Quầy: {{ l.station_name || 'Chưa phân quầy' }} · Đã giao {{ l.handed_qty }}/{{ l.quantity }}
              </p>
              <p v-if="l.note" class="text-[12px] px-2.5 py-1.5 rounded-lg bg-[#fef3c7] text-[#92400e]">
                Ghi chú: {{ l.note }}
              </p>
              <div class="flex flex-wrap items-center gap-2 pt-1">
                <template v-if="can('prep.work')">
                  <button
                    v-if="l.status === 'waiting' && !l.accepted_by"
                    type="button"
                    class="px-3 py-1.5 rounded-lg bg-[#294b3d] text-white text-[11px] font-semibold hover:bg-[#1f382e]"
                    @click="run('/lines/' + l.id + '/accept')"
                  >
                    Nhận làm
                  </button>
                  <button
                    v-if="l.status === 'waiting' && l.accepted_by && !l.started_at"
                    type="button"
                    class="px-3 py-1.5 rounded-lg bg-[#0369a1] text-white text-[11px] font-semibold hover:bg-[#075985]"
                    @click="run('/lines/' + l.id + '/start')"
                  >
                    Bắt đầu &amp; tiêu hao kho
                  </button>
                  <button
                    v-if="l.status === 'in_progress' && l.started_at"
                    type="button"
                    class="px-3 py-1.5 rounded-lg bg-[#15803d] text-white text-[11px] font-semibold hover:bg-[#166534]"
                    @click="run('/lines/' + l.id + '/ready')"
                  >
                    Hoàn tất chế biến
                  </button>
                </template>
                <button
                  v-if="can('order.confirm') && l.status === 'waiting'"
                  type="button"
                  :disabled="!reason.trim()"
                  class="px-3 py-1.5 rounded-lg bg-[#fee2e2] text-[#b91c1c] text-[11px] font-semibold hover:bg-[#fecaca] disabled:opacity-50"
                  @click="run('/lines/' + l.id + '/cancel', { reason })"
                >
                  Hủy món chưa làm
                </button>
              </div>
            </div>
          </div>
        </section>

        <!-- Tickets & Pagers Card -->
        <section v-if="can('ticket.work')" class="bg-white rounded-[14px] border border-[#e6e8df] p-5 shadow-[0_4px_20px_rgba(41,75,61,0.04)] flex flex-col gap-4">
          <h3 class="text-[15px] font-bold text-[#2f382f]">Ticket &amp; thiết bị rung</h3>
          <div class="grid grid-cols-1 sm:grid-cols-2 gap-3">
            <div>
              <label class="block text-[11px] font-semibold text-[#7a8076] mb-1">Người nhận món</label>
              <input v-model="receiver" maxlength="100" class="w-full h-9 px-3 rounded-lg border border-[#e6e8df] text-[13px]" />
            </div>
            <div>
              <label class="block text-[11px] font-semibold text-[#7a8076] mb-1">Thiết bị sẵn sàng</label>
              <select v-model="pager" class="w-full h-9 px-3 rounded-lg border border-[#e6e8df] text-[13px] bg-white">
                <option value="">Chọn thiết bị</option>
                <option v-for="p in pagers.filter((p) => ['ready', 'returned'].includes(p.status))" :key="p.id" :value="p.id">
                  {{ p.code }}
                </option>
              </select>
            </div>
          </div>

          <div v-for="t in detail.tickets" :key="t.id" class="p-3.5 rounded-xl bg-[#f7f8f3] border border-[#ebeee4] flex flex-col gap-2.5">
            <div class="flex items-center justify-between">
              <span class="font-mono font-bold text-[13px] text-[#294b3d]">{{ t.ticket_no }}</span>
              <span class="text-[11px] font-semibold text-[#7a8076]">{{ labels[t.status] || t.status }}</span>
            </div>
            <p class="text-[12px] text-[#7a8076]">
              Thiết bị: {{ t.pager_code || 'Không dùng' }} · {{ t.returned_at ? 'Đã thu hồi' : (labels[t.pager_status] || t.pager_status || 'Đang sử dụng') }}
            </p>
            <div class="flex flex-wrap gap-2">
              <button
                v-if="!t.pager_id && t.status !== 'closed'"
                type="button"
                :disabled="!pager"
                class="px-3 py-1.5 rounded-lg bg-[#294b3d] text-white text-[11px] font-semibold disabled:opacity-50"
                @click="run('/tickets/' + t.id + '/pager', { pagerId: pager })"
              >
                Cấp thiết bị
              </button>
              <button
                v-if="t.status !== 'closed'"
                type="button"
                class="px-3 py-1.5 rounded-lg bg-white border border-[#ced7c3] text-[#2f382f] text-[11px] font-semibold"
                @click="run('/tickets/' + t.id + '/call', { reason: 'Nhân viên gọi hoặc bấm bộ rung thủ công' })"
              >
                Ghi nhận gọi khách thủ công
              </button>
              <button
                v-if="t.pager_id && !t.returned_at"
                type="button"
                class="px-3 py-1.5 rounded-lg bg-white border border-[#ced7c3] text-[#2f382f] text-[11px] font-semibold"
                @click="run('/tickets/' + t.id + '/return', { reason: 'Đã nhận lại thiết bị' })"
              >
                Đã thu thiết bị
              </button>
              <button
                v-if="t.status !== 'closed'"
                type="button"
                class="px-3 py-1.5 rounded-lg bg-[#e9ede0] text-[#294b3d] text-[11px] font-semibold"
                @click="run('/tickets/' + t.id + '/close', { reason: 'Đối chiếu đã giao đủ' })"
              >
                Đóng ticket
              </button>
              <button
                v-if="t.status === 'closed' && can('ticket.reopen')"
                type="button"
                :disabled="!reason.trim()"
                class="px-3 py-1.5 rounded-lg bg-[#fef3c7] text-[#b45309] text-[11px] font-semibold disabled:opacity-50"
                @click="run('/tickets/' + t.id + '/reopen', { reason })"
              >
                Mở lại có lý do
              </button>
            </div>
            <div v-for="l in detail.lines.filter((l) => l.status === 'ready')" :key="l.id" class="flex flex-wrap gap-2 pt-1">
              <button
                type="button"
                :disabled="!receiver.trim()"
                class="px-3 py-1.5 rounded-lg bg-[#15803d] text-white text-[11px] font-semibold disabled:opacity-50"
                @click="run('/tickets/' + t.id + '/handover', { lineId: l.id, quantity: 1, receiver, note: 'Đối chiếu ticket và giao một phần' })"
              >
                Giao 1 {{ l.item_name }}
              </button>
              <button
                type="button"
                :disabled="!receiver.trim()"
                class="px-3 py-1.5 rounded-lg bg-[#294b3d] text-white text-[11px] font-semibold disabled:opacity-50"
                @click="run('/tickets/' + t.id + '/handover', { lineId: l.id, quantity: l.quantity - l.handed_qty, receiver, note: 'Đối chiếu và giao phần còn lại' })"
              >
                Giao đủ phần còn lại
              </button>
            </div>
          </div>
        </section>

        <!-- Payments Card -->
        <section v-if="can('payment.collect')" class="bg-white rounded-[14px] border border-[#e6e8df] p-5 shadow-[0_4px_20px_rgba(41,75,61,0.04)] flex flex-col gap-4">
          <div>
            <h3 class="text-[15px] font-bold text-[#2f382f]">Thu tiền thực tế đã xác nhận</h3>
            <p class="text-[12px] text-[#7a8076] mt-0.5">
              Đây là ghi nhận thủ công. Chuyển khoản/thẻ/ví chỉ xác nhận sau khi đã đối chiếu tiền thực nhận.
            </p>
          </div>

          <form
            v-if="['confirmed', 'partially_paid'].includes(detail.invoice.status)"
            class="grid grid-cols-1 sm:grid-cols-2 gap-3 p-4 rounded-xl bg-[#f7f8f3] border border-[#ebeee4]"
            @submit.prevent="run('/orders/' + detail.invoice.id + '/payments', { amount: String(amount), method, txRef: reference, note })"
          >
            <div>
              <label class="block text-[11px] font-semibold text-[#7a8076] mb-1">Số thu giữ lại (VND)</label>
              <input v-model="amount" type="number" min="1" step="1" required class="w-full h-9 px-3 rounded-lg border border-[#e6e8df] text-[13px] bg-white" />
            </div>
            <div>
              <label class="block text-[11px] font-semibold text-[#7a8076] mb-1">Phương thức</label>
              <select v-model="method" class="w-full h-9 px-3 rounded-lg border border-[#e6e8df] text-[13px] bg-white">
                <option value="cash">Tiền mặt</option>
                <option value="transfer">Chuyển khoản thủ công</option>
                <option value="card">Thẻ đã đối chiếu</option>
                <option value="wallet">Ví đã đối chiếu</option>
              </select>
            </div>
            <div>
              <label class="block text-[11px] font-semibold text-[#7a8076] mb-1">Mã giao dịch duy nhất</label>
              <input v-model="reference" maxlength="80" required class="w-full h-9 px-3 rounded-lg border border-[#e6e8df] text-[13px] bg-white" />
            </div>
            <div>
              <label class="block text-[11px] font-semibold text-[#7a8076] mb-1">Thông tin đối chiếu</label>
              <input v-model="note" maxlength="300" :required="method !== 'cash'" class="w-full h-9 px-3 rounded-lg border border-[#e6e8df] text-[13px] bg-white" />
            </div>
            <div class="sm:col-span-2 flex justify-end">
              <button type="submit" class="px-5 py-2 rounded-lg bg-[#294b3d] text-white text-[12px] font-semibold hover:bg-[#1f382e]">
                Xác nhận khoản thu
              </button>
            </div>
          </form>

          <div v-if="detail.payments.length" class="overflow-x-auto">
            <table class="w-full text-left border-collapse text-[12px]">
              <thead>
                <tr class="bg-[#f7f8f3] text-[#7a8076] border-b border-[#ebeee4]">
                  <th class="py-2 px-3">Loại</th>
                  <th class="py-2 px-3">Phương thức</th>
                  <th class="py-2 px-3 text-right">Số tiền</th>
                  <th class="py-2 px-3">Mã đối chiếu</th>
                  <th class="py-2 px-3 text-center">Trạng thái</th>
                </tr>
              </thead>
              <tbody class="divide-y divide-[#f2f4ec]">
                <tr v-for="p in detail.payments" :key="p.id">
                  <td class="py-2.5 px-3 font-medium">{{ labels[p.kind] || p.kind }}</td>
                  <td class="py-2.5 px-3">{{ labels[p.method] || p.method }}</td>
                  <td class="py-2.5 px-3 text-right font-semibold text-[#294b3d]">{{ money(p.amount) }}</td>
                  <td class="py-2.5 px-3 font-mono">{{ p.tx_ref }}</td>
                  <td class="py-2.5 px-3 text-center">
                    <span class="inline-flex items-center px-2 py-0.5 rounded-full text-[10px] font-semibold" :class="statusBadgeClass(p.status)">
                      {{ labels[p.status] || p.status }}
                    </span>
                  </td>
                </tr>
              </tbody>
            </table>
          </div>
        </section>

        <!-- Refunds Card -->
        <section v-if="can('refund.request')" class="bg-white rounded-[14px] border border-[#e6e8df] p-5 shadow-[0_4px_20px_rgba(41,75,61,0.04)] flex flex-col gap-4">
          <h3 class="text-[15px] font-bold text-[#2f382f]">Đề nghị hoàn tiền</h3>
          <form
            class="grid grid-cols-1 sm:grid-cols-3 gap-3 p-4 rounded-xl bg-[#f7f8f3] border border-[#ebeee4]"
            @submit.prevent="run('/orders/' + detail.invoice.id + '/refund-requests', { paymentId: refundPayment, amount: String(refundAmount), reason })"
          >
            <div>
              <label class="block text-[11px] font-semibold text-[#7a8076] mb-1">Khoản thu gốc</label>
              <select v-model="refundPayment" required class="w-full h-9 px-3 rounded-lg border border-[#e6e8df] text-[13px] bg-white">
                <option value="">Chọn khoản thu</option>
                <option v-for="p in detail.payments.filter((p) => p.kind === 'collect' && p.status === 'succeeded')" :key="p.id" :value="p.id">
                  {{ p.tx_ref }} · {{ money(p.amount) }}
                </option>
              </select>
            </div>
            <div>
              <label class="block text-[11px] font-semibold text-[#7a8076] mb-1">Số tiền cần hoàn</label>
              <input v-model="refundAmount" type="number" min="1" step="1" required class="w-full h-9 px-3 rounded-lg border border-[#e6e8df] text-[13px] bg-white" />
            </div>
            <div>
              <label class="block text-[11px] font-semibold text-[#7a8076] mb-1">Lý do</label>
              <input v-model="reason" required maxlength="300" class="w-full h-9 px-3 rounded-lg border border-[#e6e8df] text-[13px] bg-white" />
            </div>
            <div class="sm:col-span-3 flex justify-end">
              <button type="submit" class="px-4 py-2 rounded-lg bg-[#294b3d] text-white text-[12px] font-semibold hover:bg-[#1f382e]">
                Gửi người khác duyệt
              </button>
            </div>
          </form>

          <div v-for="a in detail.approvals" :key="a.id" class="p-3.5 rounded-xl border border-[#ebeee4] flex flex-col gap-2.5">
            <p class="text-[13px] text-[#2f382f]">
              <strong>{{ a.requester_name }}</strong> đề nghị <strong>{{ money(a.amount) }}</strong> · {{ a.reason }} ·
              <span class="font-semibold">{{ labels[a.status] || a.status }}</span>
            </p>
            <div v-if="a.status === 'pending' && can('refund.approve')" class="flex gap-2">
              <button
                type="button"
                :disabled="!reason.trim()"
                class="px-3 py-1.5 rounded-lg bg-[#15803d] text-white text-[11px] font-semibold disabled:opacity-50"
                @click="run('/approvals/' + a.id + '/decision', { approve: true, reason })"
              >
                Duyệt hoàn
              </button>
              <button
                type="button"
                :disabled="!reason.trim()"
                class="px-3 py-1.5 rounded-lg bg-[#fee2e2] text-[#b91c1c] text-[11px] font-semibold disabled:opacity-50"
                @click="run('/approvals/' + a.id + '/decision', { approve: false, reason })"
              >
                Từ chối
              </button>
            </div>
            <form
              v-if="a.status === 'approved' && !detail.payments.some((p) => p.approval_id === a.id && p.status === 'succeeded') && can('payment.collect')"
              class="grid grid-cols-1 sm:grid-cols-2 gap-2.5 pt-2"
              @submit.prevent="run('/orders/' + detail.invoice.id + '/refunds', { approvalId: a.id, txRef: reference, note })"
            >
              <input v-model="reference" maxlength="80" required placeholder="Mã giao dịch hoàn (khác khoản thu)" class="h-9 px-3 rounded-lg border border-[#e6e8df] text-[12px]" />
              <input v-model="note" maxlength="300" required placeholder="Đã hoàn thực tế cho ai, bằng cách nào" class="h-9 px-3 rounded-lg border border-[#e6e8df] text-[12px]" />
              <div class="sm:col-span-2 flex justify-end">
                <button type="submit" class="px-4 py-1.5 rounded-lg bg-[#294b3d] text-white text-[12px] font-semibold">
                  Xác nhận đã hoàn thực tế
                </button>
              </div>
            </form>
          </div>
        </section>
      </fieldset>
    </div>
  </div>
</template>
