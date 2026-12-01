<script setup>
import { ref, computed, onMounted } from 'vue'
import { api } from '@/api/client'
import { workspace } from '@/services/workspace'
import PaginationBar from '@/components/PaginationBar.vue'

const rows = ref([])
const page = ref(1)
const pageSize = 30
const pagedRows = computed(() => rows.value.slice((page.value - 1) * pageSize, page.value * pageSize))
const username = ref('')
const fullName = ref('')
const password = ref('')
const reason = ref('')
const loading = ref(true)
const error = ref('')
const message = ref('')
const busy = ref(false)

async function load() {
  if (!workspace.branch) {
    loading.value = false
    return
  }
  loading.value = true
  error.value = ''
  try {
    rows.value = await api('/api/v1/staff/users?branch=' + encodeURIComponent(workspace.branch))
  } catch (e) {
    error.value = e.message || 'Không tải được danh sách nhân viên.'
  } finally {
    loading.value = false
  }
}

async function create() {
  busy.value = true
  error.value = ''
  message.value = ''
  try {
    await api('/api/v1/staff/users', {
      method: 'POST',
      body: {
        branchId: workspace.branch,
        username: username.value,
        fullName: fullName.value,
        password: password.value,
      },
    })
    password.value = ''
    username.value = ''
    fullName.value = ''
    message.value = 'Đã cấp tài khoản nhân viên mới.'
    await load()
  } catch (e) {
    error.value = e.message || 'Không tạo được tài khoản nhân viên.'
  } finally {
    busy.value = false
  }
}

async function toggle(user) {
  busy.value = true
  error.value = ''
  message.value = ''
  try {
    await api('/api/v1/staff/users/' + user.id + '/status?branch=' + encodeURIComponent(workspace.branch), {
      method: 'POST',
      body: {
        locked: user.status === 'active',
        reason: reason.value,
      },
    })
    message.value = `Đã cập nhật trạng thái tài khoản ${user.username}.`
    await load()
  } catch (e) {
    error.value = e.message || 'Không cập nhật được trạng thái tài khoản.'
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
          Nhân sự &amp; Phân quyền
        </h1>
        <p class="text-[13px] text-[#7a8076] mt-1">
          Quản lý chi nhánh chỉ cấp tài khoản nhân viên thường tại chi nhánh mình. Không tự nâng quyền; tài khoản dùng nhiều chi nhánh cần quản trị toàn hệ thống xử lý.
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

    <fieldset :disabled="busy" class="grid grid-cols-1 lg:grid-cols-12 gap-6 items-start">
      <!-- Create Staff Form -->
      <form
        class="lg:col-span-4 bg-white rounded-[14px] border border-[#e6e8df] p-5 shadow-[0_4px_20px_rgba(41,75,61,0.04)] flex flex-col gap-4"
        @submit.prevent="create"
      >
        <h2 class="text-[15px] font-bold text-[#2f382f] pb-2 border-b border-[#f0f2eb]">
          Cấp tài khoản nhân viên
        </h2>
        <div>
          <label class="block text-[11px] font-semibold text-[#7a8076] mb-1">Tên đăng nhập</label>
          <input
            v-model="username"
            required
            minlength="3"
            maxlength="60"
            pattern="[A-Za-z0-9_.-]+"
            placeholder="vd: nhanvien.q1"
            class="w-full h-9 px-3 rounded-lg border border-[#e6e8df] text-[13px] focus:outline-none focus:border-[#294b3d]"
          />
        </div>
        <div>
          <label class="block text-[11px] font-semibold text-[#7a8076] mb-1">Họ tên</label>
          <input
            v-model="fullName"
            required
            maxlength="150"
            placeholder="Nguyễn Văn A"
            class="w-full h-9 px-3 rounded-lg border border-[#e6e8df] text-[13px] focus:outline-none focus:border-[#294b3d]"
          />
        </div>
        <div>
          <label class="block text-[11px] font-semibold text-[#7a8076] mb-1">
            Mật khẩu ban đầu (12 đến 72 byte UTF-8)
          </label>
          <input
            v-model="password"
            type="password"
            autocomplete="new-password"
            required
            minlength="12"
            maxlength="72"
            placeholder="Tối thiểu 12 ký tự"
            class="w-full h-9 px-3 rounded-lg border border-[#e6e8df] text-[13px] focus:outline-none focus:border-[#294b3d]"
          />
        </div>
        <button
          type="submit"
          class="h-10 px-5 rounded-lg bg-[#294b3d] text-white text-[12px] font-semibold hover:bg-[#1f382e] transition-colors shadow-sm"
        >
          Tạo nhân viên
        </button>
      </form>

      <!-- Staff Table -->
      <div class="lg:col-span-8 bg-white rounded-[14px] border border-[#e6e8df] shadow-[0_4px_20px_rgba(41,75,61,0.04)] overflow-hidden flex flex-col">
        <div class="p-4 border-b border-[#f0f2eb] flex flex-col sm:flex-row sm:items-center justify-between gap-3">
          <h2 class="text-[15px] font-bold text-[#2f382f]">Danh sách nhân viên ({{ rows.length }})</h2>
          <div class="flex-1 max-w-sm">
            <input
              v-model="reason"
              maxlength="300"
              placeholder="Nhập lý do trước khi khóa / mở khóa…"
              class="w-full h-9 px-3 rounded-lg border border-[#e6e8df] text-[12px] focus:outline-none focus:border-[#294b3d]"
            />
          </div>
        </div>

        <div v-if="loading && !rows.length" class="p-8 text-center text-[13px] text-[#7a8076]">
          Đang tải danh sách nhân viên…
        </div>
        <div v-else-if="!rows.length" class="p-8 text-center text-[13px] text-[#7a8076]">
          Chưa có nhân viên nào trong phạm vi chi nhánh.
        </div>
        <div v-else class="overflow-x-auto">
          <table class="w-full text-left border-collapse">
            <thead>
              <tr class="bg-[#f7f8f3] text-[11px] font-bold uppercase tracking-[0.6px] text-[#7a8076] border-b border-[#ebeee4]">
                <th class="py-3 px-4">Nhân viên</th>
                <th class="py-3 px-4">Tài khoản</th>
                <th class="py-3 px-4 text-center">Trạng thái</th>
                <th class="py-3 px-4 text-right">Thao tác</th>
              </tr>
            </thead>
            <tbody class="divide-y divide-[#f2f4ec] text-[13px] text-[#2f382f]">
              <tr v-for="u in pagedRows" :key="u.id" class="hover:bg-[#fafbf7] transition-colors">
                <td class="py-3 px-4 font-semibold">{{ u.full_name }}</td>
                <td class="py-3 px-4 font-mono text-[12px] text-[#7a8076]">@{{ u.username }}</td>
                <td class="py-3 px-4 text-center">
                  <span
                    class="inline-flex items-center px-2.5 py-0.5 rounded-full text-[11px] font-semibold"
                    :class="u.status === 'active' ? 'bg-[#dcfce7] text-[#15803d]' : 'bg-[#fee2e2] text-[#b91c1c]'"
                  >
                    {{ u.status === 'active' ? 'Đang hoạt động' : 'Đã khóa' }}
                  </span>
                </td>
                <td class="py-3 px-4 text-right">
                  <button
                    type="button"
                    :disabled="!reason.trim()"
                    class="px-3 py-1.5 rounded-lg text-[11px] font-semibold transition-colors disabled:opacity-40"
                    :class="u.status === 'active' ? 'bg-[#fee2e2] text-[#b91c1c] hover:bg-[#fecaca]' : 'bg-[#e9ede0] text-[#294b3d] hover:bg-[#dce3cf]'"
                    @click="toggle(u)"
                  >
                    {{ u.status === 'active' ? 'Khóa' : 'Mở khóa' }}
                  </button>
                </td>
              </tr>
            </tbody>
          </table>
        </div>
        <PaginationBar v-model:page="page" :page-size="pageSize" :total="rows.length" />
      </div>
    </fieldset>
  </div>
</template>
