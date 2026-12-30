import { computed, reactive, ref } from 'vue'
import { ElMessage as message } from 'element-plus'
import { confirmAction } from '@/utils/confirm'
import { addRoleUsers, pageUsersByRole, removeRoleUsers, type SystemUser } from '@/apis/systemUser'
import type { SystemRole } from '@/apis/systemRole'
import { getErrorMessage } from '@/utils/error'
import type { Id } from '@/apis/types'

/** 角色成员：已绑定成员列表 + 添加成员的候选用户，两者共用当前角色 */
export function useRoleMembers() {
  const membersOpen = ref(false)
  const memberRole = ref<SystemRole | null>(null)
  const members = ref<SystemUser[]>([])
  const memberLoading = ref(false)
  const memberKeyword = ref('')
  const memberPage = reactive({ pageNum: 1, pageSize: 10, total: 0 })

  const memberPagination = computed(() => ({
    current: memberPage.pageNum,
    pageSize: memberPage.pageSize,
    total: memberPage.total,

    pageSizeOptions: ['10', '20', '50']
  }))

  async function fetchMembers() {
    const id = memberRole.value?.id
    if (id === undefined) return
    memberLoading.value = true
    try {
      const res = await pageUsersByRole({
        roleIdEq: id,
        loginId: memberKeyword.value.trim() || undefined,
        pageNum: memberPage.pageNum,
        pageSize: memberPage.pageSize
      })
      members.value = res.data?.list ?? []
      memberPage.total = res.data?.total ?? 0
    } catch (e) {
      members.value = []
      message.error(getErrorMessage(e))
    } finally {
      memberLoading.value = false
    }
  }

  function openMembers(record: SystemRole) {
    if (record.id === undefined) return
    memberRole.value = record
    memberKeyword.value = ''
    memberPage.pageNum = 1
    membersOpen.value = true
    fetchMembers()
  }

  function onMemberTableChange(current = 1, pageSize = 20) {
    memberPage.pageNum = current ?? 1
    memberPage.pageSize = pageSize ?? 10
    fetchMembers()
  }

  function searchMembers() {
    memberPage.pageNum = 1
    fetchMembers()
  }

  function confirmRemoveMember(user: SystemUser) {
    if (memberRole.value?.id === undefined || user.id === undefined) return
    confirmAction({
      title: '移出角色',
      content: `确认将「${user.nickName || user.loginId}」移出角色「${memberRole.value.name}」？`,
      okText: '移出',
      okType: 'danger',
      async onOk() {
        try {
          await removeRoleUsers(memberRole.value!.id!, [user.id!])
          message.success(`已把「${user.nickName || user.loginId}」移出角色`)
          fetchMembers()
        } catch (e) {
          message.error(getErrorMessage(e))
        }
      }
    })
  }

  const addOpen = ref(false)
  const addLoading = ref(false)
  const candidates = ref<SystemUser[]>([])
  const candidateLoading = ref(false)
  const candidateKeyword = ref('')
  const selectedUserIds = ref<Array<string | number>>([])
  const candidatePage = reactive({ pageNum: 1, pageSize: 10, total: 0 })

  const candidatePagination = computed(() => ({
    current: candidatePage.pageNum,
    pageSize: candidatePage.pageSize,
    total: candidatePage.total,

    pageSizeOptions: ['10', '20', '50']
  }))

  function onCandidateSelectionChange(rows: SystemUser[]) {
    selectedUserIds.value = rows.map((row) => row.id as string | number)
  }

  async function fetchCandidates() {
    const id = memberRole.value?.id
    if (id === undefined) return
    candidateLoading.value = true
    try {
      const res = await pageUsersByRole({
        roleIdNe: id,
        loginId: candidateKeyword.value.trim() || undefined,
        pageNum: candidatePage.pageNum,
        pageSize: candidatePage.pageSize
      })
      candidates.value = res.data?.list ?? []
      candidatePage.total = res.data?.total ?? 0
    } catch (e) {
      candidates.value = []
      message.error(getErrorMessage(e))
    } finally {
      candidateLoading.value = false
    }
  }

  function openAddMembers() {
    selectedUserIds.value = []
    candidateKeyword.value = ''
    candidatePage.pageNum = 1
    addOpen.value = true
    fetchCandidates()
  }

  function onCandidateTableChange(current = 1, pageSize = 20) {
    candidatePage.pageNum = current ?? 1
    candidatePage.pageSize = pageSize ?? 10
    fetchCandidates()
  }

  function searchCandidates() {
    candidatePage.pageNum = 1
    fetchCandidates()
  }

  async function submitAddMembers() {
    if (memberRole.value?.id === undefined) return
    if (!selectedUserIds.value.length) {
      message.warning('请选择要添加的用户')
      return
    }
    addLoading.value = true
    try {
      await addRoleUsers(memberRole.value.id, selectedUserIds.value as Id[])
      message.success(`已把 ${selectedUserIds.value.length} 位成员加入角色`)
      addOpen.value = false
      fetchMembers()
    } catch (e) {
      message.error(getErrorMessage(e))
    } finally {
      addLoading.value = false
    }
  }

  return {
    membersOpen,
    memberRole,
    members,
    memberLoading,
    memberKeyword,
    memberPagination,
    openMembers,
    onMemberTableChange,
    searchMembers,
    confirmRemoveMember,
    addOpen,
    addLoading,
    candidates,
    candidateLoading,
    candidateKeyword,
    selectedUserIds,
    candidatePagination,
    onCandidateSelectionChange,
    openAddMembers,
    onCandidateTableChange,
    searchCandidates,
    submitAddMembers
  }
}
