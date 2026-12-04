<script setup>
import { ref, computed, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { api, command, requestId } from '@/api/client'
import { workspace, money, labels } from '@/services/workspace'

const router = useRouter()

const searchQuery = ref('')
const selectedCategory = ref('all')
const channel = ref('counter')
const tableId = ref('')
const customerId = ref('')
const customerQuery = ref('')

const products = ref([])
const tables = ref([])
const customers = ref([])
const cart = ref([])
const quote = ref(null)

const loading = ref(true)
const busy = ref(false)
const error = ref('')
const toastMessage = ref('')
let toastTimer = null
let currentRequestId = requestId()

const categories = computed(() => {
  const map = new Map([['all', 'Tất cả']])
  products.value.forEach((p) => {
    const key = p.category_name || 'Khác'
    if (!map.has(key)) map.set(key, key)
  })
  return [...map.entries()].map(([id, label]) => ({ id, label }))
})

const filteredProducts = computed(() => {
  const q = searchQuery.value.toLowerCase().trim()
  return products.value.filter((p) => {
    const cat = p.category_name || 'Khác'
    const matchCat = selectedCategory.value === 'all' || cat === selectedCategory.value
    const matchSearch = !q || (p.name || '').toLowerCase().includes(q) || (p.description || '').toLowerCase().includes(q)
    return matchCat && matchSearch
  })
})

function changed() {
  quote.value = null
  currentRequestId = requestId()
}

async function loadMenu() {
  if (!workspace.branch) {
    loading.value = false
    return
  }
  loading.value = true
  error.value = ''
  try {
    products.value = await api(
      '/api/v1/operations/menu?branch=' + encodeURIComponent(workspace.branch) + '&channel=' + encodeURIComponent(channel.value),
    )
    selectedCategory.value = 'all'
    cart.value = []
    changed()
  } catch (e) {
    error.value = e.message || 'Không tải được thực đơn.'
  } finally {
    loading.value = false
  }
}

async function loadReferences() {
  if (!workspace.branch) return
  try {
    tables.value = await api('/api/v1/operations/references/tables?branch=' + encodeURIComponent(workspace.branch))
  } catch {
    tables.value = []
  }
}

async function findMember() {
  if (!workspace.branch) return
  error.value = ''
  try {
    customers.value = await api(
      '/api/v1/operations/references/customers?branch=' +
        encodeURIComponent(workspace.branch) +
        '&q=' +
        encodeURIComponent(customerQuery.value.trim()),
    )
  } catch (e) {
    error.value = e.message
  }
}

function addToOrder(product) {
  cart.value.push({
    key: requestId(),
    itemId: product.id,
    name: product.name,
    price: Number(product.price || 0),
    quantity: 1,
    sizeId: '',
    optionIds: [],
    note: '',
    variants: product.variants || [],
  })
  changed()
}

function updateQty(line, delta) {
  line.quantity = Number(line.quantity || 1) + delta
  if (line.quantity <= 0) {
    cart.value = cart.value.filter((c) => c.key !== line.key)
  }
  changed()
}

function clearCart() {
  cart.value = []
  changed()
}

function buildPayload() {
  return {
    requestId: currentRequestId,
    branchId: workspace.branch,
    tableId: channel.value === 'table' ? tableId.value || null : null,
    customerId: customerId.value || null,
    channel: channel.value,
    lines: cart.value.map((x) => ({
      itemId: x.itemId,
      quantity: Number(x.quantity),
      sizeId: x.sizeId || null,
      optionIds: x.optionIds,
      note: x.note,
    })),
  }
}

async function verifyQuote() {
  if (!cart.value.length) return
  busy.value = true
  error.value = ''
  try {
    quote.value = await command('/quote', buildPayload())
    showNotification('✓ Đã kiểm tra giá từ máy chủ')
  } catch (e) {
    error.value = e.message
  } finally {
    busy.value = false
  }
}

async function saveOrder() {
  if (!quote.value || !cart.value.length) return
  busy.value = true
  error.value = ''
  try {
    const order = await command('/orders', buildPayload())
    cart.value = []
    quote.value = null
    await router.push('/app/orders?id=' + order.id)
  } catch (e) {
    error.value = e.message
  } finally {
    busy.value = false
  }
}

function printDraft() {
  window.print()
}

function showNotification(msg) {
  toastMessage.value = msg
  clearTimeout(toastTimer)
  toastTimer = setTimeout(() => {
    toastMessage.value = ''
  }, 2500)
}

const estimatedSubtotal = computed(() =>
  cart.value.reduce((sum, item) => sum + Number(item.price || 0) * Number(item.quantity || 0), 0),
)

onMounted(async () => {
  await Promise.all([loadMenu(), loadReferences()])
})
</script>

<template>
  <div class="p-6 lg:p-8 max-w-[1600px] mx-auto w-full">
    <div class="flex flex-wrap items-center justify-between gap-4 mb-6">
      <div class="flex flex-col">
        <span class="font-label-sm text-outline uppercase tracking-wider text-[10px]">POS STATION · BÁN HÀNG TẠI QUẦY</span>
        <h1 class="font-headline-lg text-primary text-2xl lg:text-3xl font-serif mt-0.5">Bán hàng tại quầy hoặc bàn</h1>
      </div>
      <div class="flex items-center gap-3">
        <button
          type="button"
          class="flex items-center gap-2 px-3.5 py-1.5 rounded-lg bg-surface-container-high text-on-surface-variant font-label-md text-[12px] hover:bg-surface-dim"
          @click="loadMenu"
        >
          <span class="material-symbols-outlined text-[18px]">refresh</span>
          <span>Tải lại thực đơn</span>
        </button>
      </div>
    </div>

    <p v-if="error" role="alert" class="mb-4 p-3 rounded-lg bg-[#fbebea] text-[#a23d39] text-sm">{{ error }}</p>

    <div class="flex flex-col lg:flex-row gap-6 items-start w-full">
      <!-- CỘT TRÁI: THỰC ĐƠN THẬT TỪ SERVER -->
      <div class="flex-1 w-full space-y-6 min-w-0">
        <div class="bg-[#ffffff] p-4 rounded-xl border border-[#e6e8df] shadow-sm space-y-3.5">
          <div class="flex flex-col sm:flex-row gap-3 items-stretch sm:items-center justify-between">
            <div class="relative flex-1">
              <span class="material-symbols-outlined absolute left-3.5 top-1/2 -translate-y-1/2 text-outline text-[19px]">search</span>
              <input
                v-model="searchQuery"
                class="w-full pl-11 pr-4 py-[11px] rounded-[9px] border border-[#e6e8df] bg-surface-container-low/40 font-body-md text-on-surface placeholder:text-outline text-[13px] focus:bg-[#ffffff] focus:ring-1 focus:ring-primary-container outline-none transition-all"
                placeholder="Hôm nay khách chọn món gì?"
                type="text"
              />
            </div>
            <div class="flex items-center gap-3 px-1">
              <span class="font-label-md text-outline flex items-center gap-1.5 whitespace-nowrap text-[12px]">
                <span class="w-2 h-2 rounded-full bg-secondary"></span>
                <span class="font-semibold text-on-surface">{{ filteredProducts.length }}</span> món đang bán
              </span>
            </div>
          </div>

          <div class="flex items-center gap-2 overflow-x-auto pb-1 text-nowrap">
            <button
              v-for="cat in categories"
              :key="cat.id"
              type="button"
              class="px-4 py-1.5 rounded-full font-label-md text-[12px] transition-all"
              :class="
                selectedCategory === cat.id
                  ? 'bg-primary-container text-on-primary shadow-sm'
                  : 'bg-surface-container text-on-surface-variant hover:bg-surface-container-high'
              "
              @click="selectedCategory = cat.id"
            >
              {{ cat.label }}
            </button>
          </div>
        </div>

        <div v-if="loading" class="p-10 text-center text-outline">Đang tải thực đơn…</div>
        <div v-else-if="!filteredProducts.length" class="p-10 text-center bg-white rounded-xl border border-[#e6e8df] text-outline">
          Chưa có món đang bán có giá hiệu lực cho kênh này.
        </div>
        <div v-else class="grid grid-cols-1 sm:grid-cols-2 xl:grid-cols-3 2xl:grid-cols-4 gap-5">
          <div
            v-for="(product, idx) in filteredProducts"
            :key="product.id"
            class="group bg-[#ffffff] border border-[#e6e8df] rounded-[14px] overflow-hidden flex flex-col justify-between transition-all duration-200 hover:-translate-y-1 hover:shadow-md cursor-pointer"
            @click="addToOrder(product)"
          >
            <div
              class="relative h-[150px] flex items-center justify-center overflow-hidden"
              :class="['bg-[#e9e7dc]', 'bg-[#e5eadd]', 'bg-[#f0e5d5]', 'bg-[#e2e9e8]'][idx % 4]"
            >
              <span class="absolute top-3 left-3 px-2.5 py-0.5 rounded-full font-label-sm text-[10px] font-semibold bg-[#edf2e9] text-[#557146]">
                Đang bán
              </span>
              <div class="relative w-14 h-20 rounded-b-xl border-2 border-white/70 bg-gradient-to-t from-[#745c43] via-[#dcc9a9] to-[#f1e7d1] rotate-[-9deg] group-hover:rotate-0 transition-transform duration-300 shadow-md"></div>
            </div>

            <div class="p-[17px] flex flex-col flex-1 justify-between">
              <div>
                <span class="font-label-sm uppercase tracking-[1px] text-outline text-[9px] font-semibold">
                  {{ product.category_name || 'THỰC ĐƠN' }}
                </span>
                <h3 class="font-label-lg font-bold text-[#2f382f] text-[14px] group-hover:text-primary transition-colors mt-0.5">
                  {{ product.name }}
                </h3>
                <p class="font-body-sm text-[#7a8076] text-[11px] line-clamp-2 mt-0.5">{{ product.description || '—' }}</p>
                <p v-if="product.allergen_note" class="mt-1 text-[10px] text-[#997139] bg-[#fcf1de] px-2 py-0.5 rounded">
                  Dị ứng: {{ product.allergen_note }}
                </p>
              </div>
              <div class="flex items-center justify-between pt-1 mt-[14px]">
                <span class="font-label-lg font-bold text-primary-container text-[15px]">{{ money(product.price) }}</span>
                <button
                  class="px-3.5 py-[7px] rounded-lg bg-[#294b3d] text-on-primary font-label-md text-[12px] font-semibold flex items-center gap-1 hover:bg-primary transition-colors active:scale-95"
                  type="button"
                  @click.stop="addToOrder(product)"
                >
                  <span class="material-symbols-outlined text-[15px]">add</span>
                  <span>Thêm</span>
                </button>
              </div>
            </div>
          </div>
        </div>
      </div>

      <!-- CỘT PHẢI: ĐƠN ĐANG SOẠN -->
      <aside class="w-full lg:w-[340px] flex-shrink-0 bg-[#ffffff] border border-[#e6e8df] rounded-[16px] p-5 shadow-[0_4px_20px_rgba(0,0,0,0.03)] lg:sticky lg:top-[100px] self-start flex flex-col">
        <div class="flex items-center justify-between">
          <span class="font-label-sm uppercase tracking-[1.5px] text-outline text-[10px] font-bold">TẠI QUẦY</span>
          <span class="px-2 py-0.5 rounded-[5px] text-[10px] font-medium" :class="quote ? 'bg-[#edf2e9] text-[#557146]' : 'bg-[#f0f0e9] text-[#878974]'">
            {{ quote ? 'Đã xác thực giá' : 'Chưa kiểm tra giá' }}
          </span>
        </div>
        <h2 class="font-headline-sm text-[#2f382f] font-bold text-[18px] mt-1">Đơn đang soạn</h2>

        <!-- Kênh bán -->
        <div class="grid grid-cols-3 gap-1 p-1 rounded-xl bg-surface-container-low font-label-md my-3">
          <button
            type="button"
            class="py-1.5 px-2 rounded-lg text-[11px] transition-all"
            :class="channel === 'counter' ? 'bg-white text-primary font-semibold shadow-sm' : 'text-on-surface-variant'"
            @click="channel = 'counter'; loadMenu()"
          >
            Tại quầy
          </button>
          <button
            type="button"
            class="py-1.5 px-2 rounded-lg text-[11px] transition-all"
            :class="channel === 'table' ? 'bg-white text-primary font-semibold shadow-sm' : 'text-on-surface-variant'"
            @click="channel = 'table'; loadMenu()"
          >
            Tại bàn
          </button>
          <button
            type="button"
            class="py-1.5 px-2 rounded-lg text-[11px] transition-all"
            :class="channel === 'takeaway' ? 'bg-white text-primary font-semibold shadow-sm' : 'text-on-surface-variant'"
            @click="channel = 'takeaway'; loadMenu()"
          >
            Mang đi
          </button>
        </div>

        <div v-if="channel === 'table'" class="mb-3 space-y-1">
          <label class="font-label-sm text-outline text-[10px] uppercase font-semibold">Chọn bàn</label>
          <select
            v-model="tableId"
            class="w-full rounded-[8px] border border-[#dce0d5] px-3 py-2 text-[12px] bg-surface-container-low/40"
            @change="changed"
          >
            <option value="">Chọn bàn</option>
            <option v-for="t in tables" :key="t.id" :value="t.id">{{ t.code }} · {{ labels[t.status] || t.status }}</option>
          </select>
        </div>

        <!-- Tìm khách hàng thành viên -->
        <div class="mb-3 space-y-1.5">
          <label class="font-label-sm text-outline text-[10px] uppercase font-semibold">Thành viên (tùy chọn)</label>
          <div class="flex gap-1.5">
            <input
              v-model="customerQuery"
              maxlength="150"
              placeholder="Mã, SĐT hoặc email..."
              class="flex-1 rounded-[8px] border border-[#dce0d5] px-2.5 py-1.5 text-[12px]"
            />
            <button
              type="button"
              class="px-3 py-1.5 rounded-[8px] border border-[#e6e8df] bg-surface-container-low text-[11px] font-semibold hover:bg-surface-container"
              @click="findMember"
            >
              Tìm
            </button>
          </div>
          <select
            v-model="customerId"
            class="w-full rounded-[8px] border border-[#dce0d5] px-2.5 py-1.5 text-[12px] bg-surface-container-low/40"
            @change="changed"
          >
            <option value="">Khách vãng lai</option>
            <option v-for="c in customers" :key="c.id" :value="c.id">{{ c.full_name }} · {{ c.member_code }}</option>
          </select>
        </div>

        <!-- Danh sách món trong giỏ -->
        <div class="space-y-2.5 max-h-[320px] overflow-y-auto pr-1 border-y border-[#e6e8df] py-3 mb-4">
          <div v-if="!cart.length" class="py-6 text-center text-outline font-body-sm">
            Chọn một món để bắt đầu.
          </div>
          <div
            v-for="line in cart"
            :key="line.key"
            class="bg-surface-container-low/50 p-2.5 rounded-xl space-y-2"
          >
            <div class="flex items-center justify-between gap-2">
              <div class="flex-1 min-w-0">
                <h4 class="font-label-md text-on-surface font-bold text-[13px] truncate">{{ line.name }}</h4>
                <div class="font-label-md text-primary font-semibold text-[12px]">
                  {{ money(line.price * line.quantity) }}
                </div>
              </div>
              <div class="flex items-center gap-1 bg-[#ffffff] p-1 rounded-lg border border-[#e6e8df]">
                <button
                  type="button"
                  class="w-[24px] h-[25px] rounded-[6px] border border-[#dce0d5] flex items-center justify-center text-outline hover:bg-surface-container"
                  @click="updateQty(line, -1)"
                >
                  <span class="material-symbols-outlined text-[14px]">remove</span>
                </button>
                <span class="font-label-md text-on-surface font-bold text-[12px] w-[22px] text-center">{{ line.quantity }}</span>
                <button
                  type="button"
                  class="w-[24px] h-[25px] rounded-[6px] border border-[#dce0d5] flex items-center justify-center text-outline hover:bg-surface-container"
                  @click="updateQty(line, 1)"
                >
                  <span class="material-symbols-outlined text-[14px]">add</span>
                </button>
              </div>
            </div>

            <div v-if="line.variants?.length" class="space-y-1">
              <select
                v-if="line.variants.some((v) => v.kind === 'size')"
                v-model="line.sizeId"
                class="w-full rounded border border-[#dce0d5] px-2 py-1 text-[11px] bg-white"
                @change="changed"
              >
                <option value="">Kích cỡ mặc định</option>
                <option v-for="v in line.variants.filter((v) => v.kind === 'size')" :key="v.id" :value="v.id">
                  {{ v.name }}
                </option>
              </select>
              <div class="flex flex-wrap gap-2">
                <label
                  v-for="v in line.variants.filter((v) => v.kind !== 'size')"
                  :key="v.id"
                  class="inline-flex items-center gap-1 text-[11px]"
                >
                  <input v-model="line.optionIds" type="checkbox" :value="v.id" @change="changed" />
                  <span>{{ v.name }}</span>
                </label>
              </div>
            </div>

            <input
              v-model="line.note"
              maxlength="300"
              placeholder="Ghi chú món (ít đá, ít ngọt...)"
              class="w-full rounded border border-[#dce0d5] px-2 py-1 text-[11px] bg-white"
              @input="changed"
            />
          </div>
        </div>

        <div class="flex items-center justify-between mb-4">
          <span class="font-label-md text-[#7a8076] text-[13px]">
            {{ quote ? 'Tổng thanh toán' : 'Tạm tính' }}
          </span>
          <span class="font-currency-stat text-[#294b3d] text-[22px] font-bold">
            {{ quote ? money(quote.total) : money(estimatedSubtotal) }}
          </span>
        </div>

        <div class="space-y-2">
          <button
            class="w-full py-[10px] rounded-[9px] bg-[#ffffff] border border-[#294b3d] text-[#294b3d] font-label-md font-semibold text-[12px] flex items-center justify-center gap-2 hover:bg-[#edf2e9] disabled:opacity-50"
            type="button"
            :disabled="busy || !cart.length"
            @click="verifyQuote"
          >
            <span class="material-symbols-outlined text-[17px]">calculate</span>
            <span>Kiểm tra giá</span>
          </button>

          <button
            class="w-full py-[11px] rounded-[9px] bg-[#294b3d] text-on-primary font-label-md font-semibold text-[13px] flex items-center justify-center gap-2 hover:bg-primary transition-all shadow-sm disabled:opacity-50"
            type="button"
            :disabled="busy || !quote || !cart.length"
            @click="saveOrder"
          >
            <span class="material-symbols-outlined text-[18px]">save</span>
            <span>Lưu đơn để xác nhận</span>
          </button>

          <button
            class="w-full py-[10px] rounded-[9px] bg-[#ffffff] border border-[#e6e8df] text-[#2f382f] font-label-md font-semibold text-[12px] flex items-center justify-center gap-2 hover:bg-surface-container disabled:opacity-50"
            type="button"
            :disabled="!cart.length"
            @click="printDraft"
          >
            <span class="material-symbols-outlined text-[17px]">print</span>
            <span>In phiếu soạn đơn</span>
          </button>

          <div class="text-center pt-0.5">
            <button
              class="font-label-md text-[#a23d39] text-[11px] font-semibold hover:underline inline-flex items-center gap-1"
              type="button"
              @click="clearCart"
            >
              <span class="material-symbols-outlined text-[13px]">delete_sweep</span>
              <span>Xóa danh sách đang soạn</span>
            </button>
          </div>
        </div>
      </aside>
    </div>

    <div
      v-if="toastMessage"
      class="fixed bottom-6 right-6 bg-primary-container text-on-primary px-4 py-2.5 rounded-lg shadow-xl font-label-md z-50 transition-all"
    >
      {{ toastMessage }}
    </div>
  </div>
</template>
