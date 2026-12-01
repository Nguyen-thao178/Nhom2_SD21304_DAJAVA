<script setup>
import { ref, computed, watch, onMounted } from 'vue'
import { useRoute } from 'vue-router'
import { api } from '@/api/client'
import PaginationBar from '@/components/PaginationBar.vue'

const route = useRoute()

const protectedTables = new Set([
  'invoice',
  'invoice_line',
  'invoice_line_ingredient',
  'payment',
  'ticket',
  'pager_device',
  'shift',
  'cash_entry',
  'stock_lot',
  'stock_movement',
  'point_ledger',
  'fulfillment_event',
  'audit_log',
  'approval_request',
  'async_operation',
  'dining_session',
])

const managed = new Set([
  'id',
  'created_at',
  'updated_at',
  'password_hash',
  'pin_hash',
  'failed_count',
  'locked_until',
  'refresh_version',
  'paid_total',
  'handed_qty',
  'qty_remaining',
  'reserved_qty',
  'points_balance',
  'balance_after',
  'actor_id',
  'created_by',
  'staff_id',
  'requested_by',
  'issued_by',
  'opened_by',
  'approved_by',
  'approver_id',
  'paid_amount',
  'qty_received',
  'qty_rejected',
  'used_count',
])

const tableNames = {
  app_user: 'Tài khoản',
  approval_request: 'Đề nghị phê duyệt',
  async_operation: 'Tác vụ nền',
  audit_log: 'Nhật ký thao tác',
  branch: 'Chi nhánh',
  cash_entry: 'Thu chi trong ca',
  combo_item: 'Thành phần combo',
  complaint: 'Phản hồi & khiếu nại',
  customer: 'Khách hàng',
  dining_session: 'Phiên phục vụ',
  dining_table: 'Bàn',
  fulfillment_event: 'Lịch sử giao món',
  ingredient: 'Nguyên liệu',
  ingredient_unit: 'Quy đổi đơn vị',
  integration_config: 'Kết nối đối tác',
  invoice: 'Đơn hàng / Hóa đơn',
  invoice_line: 'Chi tiết món',
  invoice_line_ingredient: 'Nguyên liệu theo món',
  menu_item: 'Món & combo',
  menu_variant: 'Kích cỡ & tùy chọn',
  pager_device: 'Thiết bị rung',
  payment: 'Thanh toán & hoàn tiền',
  point_ledger: 'Sổ điểm thành viên',
  price_rule: 'Bảng giá',
  promotion: 'Khuyến mãi',
  purchase_order: 'Đơn mua',
  purchase_order_line: 'Chi tiết đơn mua',
  recipe: 'Công thức',
  recipe_line: 'Định lượng công thức',
  shift: 'Ca làm việc',
  shift_assignment: 'Phân công ca',
  station: 'Quầy chế biến',
  stock_document: 'Chứng từ kho',
  stock_document_line: 'Chi tiết chứng từ',
  stock_lot: 'Lô nguyên liệu',
  stock_movement: 'Sổ kho',
  supplier: 'Nhà cung cấp',
  ticket: 'Ticket nhận món',
  user_access: 'Quyền truy cập',
}

const shortcuts = [
  'menu_item',
  'dining_table',
  'ingredient',
  'customer',
  'supplier',
  'purchase_order',
  'invoice',
  'branch',
]

const catalog = ref([])
const selectedTable = ref(String(route.query.table || 'menu_item'))
const dropdownOpen = ref(false)
const searchQuery = ref('')
const rows = ref([])
const page = ref(1)
const pageSize = 30
const schema = ref(null)
const after = ref('')
const busy = ref(false)
const error = ref('')

const editModalOpen = ref(false)
const readOnlyMode = ref(false)
const editingRow = ref(null)
const formBody = ref({})
const formError = ref('')

const endpoint = () => '/api/v1/' + selectedTable.value.replaceAll('_', '-')

const canWriteTable = computed(
  () => !protectedTables.has(selectedTable.value) && !['app_user', 'user_access'].includes(selectedTable.value),
)

const displayColumns = computed(() => {
  if (!rows.value.length) return []
  return Object.keys(rows.value[0])
    .filter((k) => !['id', 'updated_at', 'password_hash', 'pin_hash'].includes(k))
    .slice(0, 7)
})

const filteredRows = computed(() => {
  const q = searchQuery.value.toLowerCase().trim()
  if (!q) return rows.value
  return rows.value.filter((row) =>
    Object.values(row).some((val) => val !== null && val !== undefined && String(val).toLowerCase().includes(q)),
  )
})

const pagedRows = computed(() => filteredRows.value.slice((page.value - 1) * pageSize, page.value * pageSize))

watch(filteredRows, () => {
  if ((page.value - 1) * pageSize >= filteredRows.value.length) {
    page.value = 1
  }
})

const editableColumns = computed(() => {
  if (!schema.value?.columns) return []
  return readOnlyMode.value ? schema.value.columns : schema.value.columns.filter((c) => !managed.has(c.name))
})

function formatCell(val) {
  if (val === null || val === undefined) return '—'
  if (typeof val === 'boolean') return val ? 'Có' : 'Không'
  if (typeof val === 'object') return JSON.stringify(val)
  return String(val)
}

async function loadTable(append = false) {
  busy.value = true
  error.value = ''
  try {
    if (!append) {
      rows.value = []
      after.value = ''
      schema.value = await api(endpoint() + '/schema')
    }
    const data = await api(endpoint() + '?size=50' + (append && after.value ? '&after=' + encodeURIComponent(after.value) : ''))
    rows.value.push(...data)
    after.value = data.length === 50 ? data.at(-1).id : ''
  } catch (e) {
    error.value = e.message || 'Không tải được dữ liệu bảng.'
  } finally {
    busy.value = false
  }
}

function selectTable(name) {
  selectedTable.value = name
  dropdownOpen.value = false
  loadTable(false)
}

function openModal(row, readOnly = false) {
  if (!schema.value?.columns) return
  readOnlyMode.value = readOnly
  editingRow.value = row
  formError.value = ''
  const next = {}
  for (const c of schema.value.columns) {
    if (!readOnly && managed.has(c.name)) continue
    if (row) {
      next[c.name] = ['jsonb', '_uuid'].includes(c.type) && row[c.name] != null ? JSON.stringify(row[c.name], null, 2) : row[c.name] ?? ''
    } else {
      next[c.name] = c.type === 'bool' ? false : ''
    }
  }
  formBody.value = next
  editModalOpen.value = true
}

async function saveRecord() {
  busy.value = true
  formError.value = ''
  try {
    const payload = {}
    for (const c of schema.value.columns) {
      if (managed.has(c.name)) continue
      const val = formBody.value[c.name]
      if (!editingRow.value && (val === '' || val === null || val === undefined)) continue
      if (editingRow.value && c.name === 'status' && val === editingRow.value[c.name]) continue
      if (val === '' && c.nullable) {
        payload[c.name] = null
      } else if (['jsonb', '_uuid'].includes(c.type) && val !== '' && val !== null) {
        payload[c.name] = typeof val === 'string' ? JSON.parse(val) : val
      } else if (c.type === 'bool') {
        payload[c.name] = val === true || val === 'true'
      } else {
        payload[c.name] = val
      }
    }

    await api(endpoint() + (editingRow.value ? '/' + editingRow.value.id : ''), {
      method: editingRow.value ? 'PATCH' : 'POST',
      headers: editingRow.value ? { 'X-Expected-Updated-At': editingRow.value.updated_at || editingRow.value.created_at } : {},
      body: payload,
    })
    editModalOpen.value = false
    await loadTable(false)
  } catch (e) {
    formError.value = e.message || 'Không lưu được bản ghi.'
  } finally {
    busy.value = false
  }
}

async function deleteRow(row) {
  if (!window.confirm('Ngừng hoặc xóa bản ghi này?')) return
  busy.value = true
  error.value = ''
  try {
    await api(endpoint() + '/' + row.id, {
      method: 'DELETE',
      headers: { 'X-Expected-Updated-At': row.updated_at || row.created_at },
    })
    await loadTable(false)
  } catch (e) {
    error.value = e.message || 'Không xóa được bản ghi.'
  } finally {
    busy.value = false
  }
}

function exportJson() {
  const blob = new Blob([JSON.stringify(filteredRows.value, null, 2)], { type: 'application/json;charset=utf-8' })
  const url = URL.createObjectURL(blob)
  const link = document.createElement('a')
  link.href = url
  link.download = `${selectedTable.value}.json`
  link.click()
  URL.revokeObjectURL(url)
}

watch(
  () => route.query.table,
  (val) => {
    const next = val ? String(val) : 'menu_item'
    if (next !== selectedTable.value) {
      selectedTable.value = next
      loadTable(false)
    }
  },
)

onMounted(async () => {
  try {
    catalog.value = await api('/api/v1/database/catalog')
  } catch {
    catalog.value = Object.keys(tableNames).map((name) => ({ name }))
  }
  await loadTable(false)
})
</script>

<template>
  <div class="px-6 lg:px-8 py-7 space-y-6">
    <!-- PAGE HEADER -->
    <div class="flex flex-col md:flex-row md:items-end justify-between gap-4">
      <div>
        <div class="flex items-center gap-2 mb-1.5">
          <span class="inline-block w-2 h-2 rounded-full bg-secondary"></span>
          <span class="font-label-sm text-secondary uppercase tracking-[1.5px]">
            Cơ sở dữ liệu &amp; Quản trị hệ thống · {{ catalog.length }} Bảng
          </span>
        </div>
        <h1 class="font-headline-lg text-primary text-3xl font-medium tracking-tight">
          {{ tableNames[selectedTable] || selectedTable }}
        </h1>
        <p class="font-body-md text-on-surface-variant mt-1">
          Dữ liệu lấy trực tiếp từ PostgreSQL qua API /api/v1/{{ selectedTable.replaceAll('_', '-') }}.
        </p>
      </div>
    </div>

    <!-- TOOLBAR PANEL -->
    <div class="bg-surface-container-lowest rounded-xl p-4 shadow-sm space-y-4">
      <div class="flex flex-col lg:flex-row lg:items-center justify-between gap-3">
        <div class="flex flex-wrap items-center gap-3 flex-1">
          <!-- Table selector -->
          <div class="relative min-w-[280px] sm:min-w-[320px]">
            <div
              class="flex items-center gap-2 bg-surface-container-low px-3.5 py-2.5 rounded-lg text-on-surface font-label-md cursor-pointer hover:bg-surface-container transition-colors"
              @click="dropdownOpen = !dropdownOpen"
            >
              <span class="material-symbols-outlined text-[18px] text-primary">table_chart</span>
              <span class="font-semibold text-primary truncate flex-1">
                {{ selectedTable }}
                <span class="font-normal text-on-surface-variant">({{ tableNames[selectedTable] || selectedTable }})</span>
              </span>
              <span class="material-symbols-outlined text-[18px] text-outline">expand_more</span>
            </div>

            <div
              v-if="dropdownOpen"
              class="absolute top-full left-0 mt-1.5 w-full bg-surface-container-lowest rounded-xl shadow-xl z-30 p-2 space-y-1 max-h-72 overflow-y-auto border border-[#e6e8df]"
            >
              <button
                v-for="t in catalog"
                :key="t.name"
                type="button"
                class="w-full text-left px-3 py-2 rounded-lg font-label-md flex items-center justify-between transition-colors"
                :class="
                  selectedTable === t.name
                    ? 'bg-surface-container font-semibold text-primary'
                    : 'text-on-surface hover:bg-surface-container-low'
                "
                @click="selectTable(t.name)"
              >
                <span>{{ t.name }}</span>
                <span class="font-label-sm text-outline">{{ tableNames[t.name] || '' }}</span>
              </button>
            </div>
          </div>

          <!-- Search -->
          <div class="relative w-full sm:w-[320px]">
            <span class="material-symbols-outlined absolute left-3.5 top-1/2 -translate-y-1/2 text-outline text-[18px]">search</span>
            <input
              v-model="searchQuery"
              class="w-full h-10 pl-10 pr-3.5 rounded-lg bg-surface-container-low text-on-surface placeholder:text-outline font-body-md focus:bg-surface-container-lowest focus:ring-2 focus:ring-primary-container outline-none transition-all"
              placeholder="Lọc trong danh sách đang hiển thị…"
              type="text"
            />
          </div>
        </div>

        <div class="flex items-center gap-2.5">
          <button
            type="button"
            class="flex items-center gap-1.5 px-3.5 py-2.5 rounded-lg bg-surface-container-low hover:bg-surface-container text-on-surface font-label-md transition-colors"
            @click="exportJson"
          >
            <span class="material-symbols-outlined text-[18px] text-secondary">file_download</span>
            <span>Xuất JSON</span>
          </button>
          <button
            v-if="canWriteTable"
            type="button"
            :disabled="busy"
            class="flex items-center gap-2 px-4 py-2.5 rounded-lg bg-primary hover:bg-primary-container text-on-primary font-label-md font-semibold transition-all shadow-sm disabled:opacity-50"
            @click="openModal(null, false)"
          >
            <span class="material-symbols-outlined text-[18px]">add</span>
            <span>Thêm mới bản ghi</span>
          </button>
        </div>
      </div>

      <!-- MODULE SHORTCUTS -->
      <div class="pt-3 border-t border-surface-container-high flex flex-wrap items-center gap-2">
        <span class="font-label-sm text-outline uppercase tracking-wider mr-1 flex items-center gap-1">
          <span class="material-symbols-outlined text-[14px]">share</span> Truy cập nhanh:
        </span>
        <button
          v-for="s in shortcuts"
          :key="s"
          type="button"
          class="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-full font-label-sm transition-colors"
          :class="
            selectedTable === s
              ? 'bg-primary text-on-primary font-semibold shadow-sm'
              : 'bg-surface-container-low hover:bg-surface-container text-on-surface'
          "
          @click="selectTable(s)"
        >
          <span>{{ tableNames[s] || s }}</span>
        </button>
      </div>
    </div>

    <div v-if="!canWriteTable" class="bg-surface-container-low/70 rounded-xl p-3.5 flex items-start gap-3">
      <span class="material-symbols-outlined text-[18px] text-primary mt-0.5">info</span>
      <p class="font-body-sm text-on-surface-variant leading-relaxed">
        Bảng <strong>{{ selectedTable }}</strong> là dữ liệu vận hành/nhật ký chỉ đọc tại đây để đảm bảo toàn vẹn nghiệp vụ.
      </p>
    </div>

    <p v-if="error" role="alert" class="p-3 rounded-lg bg-[#fbebea] text-[#a23d39] text-sm">{{ error }}</p>

    <!-- DATA TABLE CONTAINER -->
    <div class="bg-surface-container-lowest rounded-xl shadow-sm overflow-hidden flex flex-col">
      <div class="px-5 py-3.5 bg-surface-container-lowest flex flex-wrap items-center justify-between gap-2">
        <span class="font-label-md text-on-surface font-semibold">
          Hiển thị {{ filteredRows.length }} / {{ rows.length }} bản ghi đã tải
        </span>
        <button
          type="button"
          :disabled="busy"
          class="flex items-center gap-1 font-label-md text-outline hover:text-primary transition-colors px-2.5 py-1 rounded bg-surface-container-low hover:bg-surface-container"
          @click="loadTable(false)"
        >
          <span class="material-symbols-outlined text-[16px]">refresh</span>
          <span>Làm mới</span>
        </button>
      </div>

      <div v-if="busy && !rows.length" class="p-10 text-center text-outline text-sm">Đang tải dữ liệu từ server…</div>
      <div v-else-if="!filteredRows.length" class="p-10 text-center text-outline text-sm">Chưa có dữ liệu phù hợp.</div>
      <div v-else class="overflow-x-auto">
        <table class="w-full text-left border-collapse">
          <thead>
            <tr class="bg-surface-container-high/60 text-outline font-label-sm uppercase tracking-wider">
              <th v-for="col in displayColumns" :key="col" class="py-3 px-4 font-semibold whitespace-nowrap">{{ col }}</th>
              <th class="py-3 px-4 font-semibold text-center whitespace-nowrap">Thao tác</th>
            </tr>
          </thead>
          <tbody class="font-body-sm text-on-surface divide-y divide-surface-container-low">
            <tr v-for="row in pagedRows" :key="row.id" class="hover:bg-surface-container-low/40 transition-colors">
              <td v-for="col in displayColumns" :key="col" class="py-3 px-4 max-w-[240px] truncate" :title="formatCell(row[col])">
                {{ formatCell(row[col]) }}
              </td>
              <td class="py-3 px-4 text-center whitespace-nowrap">
                <div class="flex items-center justify-center gap-2.5 font-label-sm">
                  <button
                    type="button"
                    class="text-on-surface-variant hover:text-primary transition-colors flex items-center gap-0.5"
                    @click="openModal(row, true)"
                  >
                    <span class="material-symbols-outlined text-[15px]">visibility</span>
                    <span>Chi tiết</span>
                  </button>
                  <button
                    v-if="canWriteTable"
                    type="button"
                    class="text-primary font-semibold hover:underline flex items-center gap-0.5"
                    @click="openModal(row, false)"
                  >
                    <span class="material-symbols-outlined text-[15px]">edit_note</span>
                    <span>Sửa</span>
                  </button>
                  <button
                    v-if="canWriteTable"
                    type="button"
                    class="text-outline hover:text-error transition-colors flex items-center gap-0.5"
                    @click="deleteRow(row)"
                  >
                    <span class="material-symbols-outlined text-[15px]">delete</span>
                    <span>Xóa</span>
                  </button>
                </div>
              </td>
            </tr>
          </tbody>
        </table>
      </div>
      <PaginationBar v-model:page="page" :page-size="pageSize" :total="filteredRows.length" />

      <div class="p-4 bg-surface-container-lowest border-t border-surface-container-high flex items-center justify-between gap-3">
        <span class="font-body-sm text-outline">Đã tải {{ rows.length }} bản ghi</span>
        <button
          v-if="after"
          :disabled="busy"
          class="px-3.5 py-1.5 rounded-lg bg-surface-container-high hover:bg-surface-dim text-primary font-label-md font-semibold transition-colors flex items-center gap-1 disabled:opacity-50"
          type="button"
          @click="loadTable(true)"
        >
          <span class="material-symbols-outlined text-[16px]">downloading</span>
          <span>+ Tải thêm 50 bản ghi</span>
        </button>
      </div>
    </div>

    <!-- DYNAMIC EDITOR DIALOG / MODAL -->
    <div
      v-if="editModalOpen"
      class="fixed inset-0 z-50 flex items-center justify-center p-4 bg-tertiary-container/60 backdrop-blur-sm"
      @click.self="editModalOpen = false"
    >
      <div class="relative w-full max-w-[760px] bg-surface-container-lowest rounded-2xl shadow-2xl overflow-hidden flex flex-col max-h-[92vh]">
        <div class="px-6 py-4 bg-surface-container-lowest flex items-start justify-between border-b border-surface-container-high">
          <div>
            <span class="font-label-sm text-secondary uppercase tracking-[1.2px]">
              {{ selectedTable }} · {{ readOnlyMode ? 'Chi tiết' : editingRow ? 'Chỉnh sửa' : 'Thêm mới' }}
            </span>
            <h2 class="font-headline-md text-primary mt-0.5">
              {{ readOnlyMode ? 'Chi tiết bản ghi' : editingRow ? 'Chỉnh sửa bản ghi' : 'Thêm bản ghi mới' }}
            </h2>
          </div>
          <button
            type="button"
            class="p-1 rounded-lg text-outline hover:text-on-surface hover:bg-surface-container transition-colors"
            @click="editModalOpen = false"
          >
            <span class="material-symbols-outlined text-[20px]">close</span>
          </button>
        </div>

        <form class="p-6 space-y-5 overflow-y-auto" @submit.prevent="saveRecord">
          <p v-if="formError" class="p-3 rounded-lg bg-error-container/40 text-on-error-container text-xs">{{ formError }}</p>

          <div class="grid grid-cols-1 md:grid-cols-2 gap-4">
            <div
              v-for="c in editableColumns"
              :key="c.name"
              :class="['jsonb', '_uuid', 'text'].includes(c.type) ? 'md:col-span-2' : ''"
              class="space-y-1.5"
            >
              <div class="flex items-center justify-between">
                <label class="font-label-md text-on-surface font-semibold">{{ c.name }}</label>
                <span class="font-mono text-[10px] text-outline">{{ c.type }}{{ c.nullable ? '' : ' · NOT NULL' }}</span>
              </div>
              <textarea
                v-if="['jsonb', '_uuid', 'text'].includes(c.type)"
                v-model="formBody[c.name]"
                :disabled="readOnlyMode"
                rows="3"
                class="w-full p-2.5 font-mono text-[12px] rounded-lg bg-surface-container-low text-on-surface focus:ring-2 focus:ring-primary outline-none disabled:opacity-70"
              ></textarea>
              <select
                v-else-if="c.type === 'bool'"
                v-model="formBody[c.name]"
                :disabled="readOnlyMode"
                class="w-full h-10 px-3 rounded-lg bg-surface-container-low text-on-surface font-body-md outline-none disabled:opacity-70"
              >
                <option :value="true">Có</option>
                <option :value="false">Không</option>
              </select>
              <input
                v-else
                v-model="formBody[c.name]"
                :disabled="readOnlyMode"
                :maxlength="c.maxLength || 10000"
                class="w-full h-10 px-3 rounded-lg bg-surface-container-low text-on-surface font-body-md focus:ring-2 focus:ring-primary outline-none disabled:opacity-70"
              />
            </div>
          </div>

          <div class="pt-4 border-t border-surface-container-high flex items-center justify-end gap-2.5">
            <button
              class="px-4 py-2 rounded-lg bg-surface-container hover:bg-surface-container-high text-on-surface font-label-md transition-colors"
              type="button"
              @click="editModalOpen = false"
            >
              {{ readOnlyMode ? 'Đóng' : 'Hủy bỏ' }}
            </button>
            <button
              v-if="!readOnlyMode"
              :disabled="busy"
              class="px-5 py-2 rounded-lg bg-primary hover:bg-primary-container text-on-primary font-label-md font-semibold transition-all shadow-sm flex items-center gap-1.5 disabled:opacity-50"
              type="submit"
            >
              <span class="material-symbols-outlined text-[17px]">save</span>
              <span>{{ busy ? 'Đang lưu…' : 'Lưu lên server' }}</span>
            </button>
          </div>
        </form>
      </div>
    </div>
  </div>
</template>
