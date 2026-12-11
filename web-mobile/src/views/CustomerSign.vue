<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import { showToast } from 'vant'
import { clientSignContract, fetchPublicContract } from '@/api/contract'
import { errorMessage } from '@/api/http'
import ContractDocument from '@/components/ContractDocument.vue'
import SignaturePad from '@/components/SignaturePad.vue'
import type { PublicContractView, SignResult } from '@/types/api'

const route = useRoute()
const contractNo = String(route.query.sign || '')
const code = String(route.query.code || '')
const contract = ref<PublicContractView | null>(null)
const result = ref<SignResult | null>(null)
const loading = ref(true)
const error = ref('')
const signaturePad = ref<InstanceType<typeof SignaturePad>>()
const submitting = ref(false)

async function load() {
  if (!contractNo || !code) {
    error.value = '链接缺少合同号或签署码'
    loading.value = false
    return
  }
  loading.value = true
  try {
    contract.value = await fetchPublicContract(contractNo, code)
  } catch (err) {
    error.value = errorMessage(err)
  } finally {
    loading.value = false
  }
}

async function submit() {
  if (!signaturePad.value || signaturePad.value.isEmpty()) {
    showToast('请先手写签名')
    return
  }
  submitting.value = true
  try {
    result.value = await clientSignContract(contractNo, code, signaturePad.value.getDataUrl())
  } catch (err) {
    error.value = errorMessage(err)
    contract.value = null
  } finally {
    submitting.value = false
  }
}

onMounted(load)
</script>

<template>
  <div class="customer-sign-page screen">
    <div v-if="loading" class="loading">
      <van-loading size="26px">正在校验签署链接...</van-loading>
    </div>

    <section v-else-if="result" class="auth-ok done-page">
      <div class="big">✓</div>
      <h3>签署完成</h3>
      <p>{{ result.message }}</p>
      <p class="result-note">合同号：{{ result.contractNo }}<br />本链接已失效，如需查看合同请联系业务员。</p>
    </section>

    <section v-else-if="error" class="auth-ok fail-page">
      <div class="big">🚫</div>
      <h3>无法打开合同</h3>
      <p>{{ error }}</p>
      <p class="result-note">请联系业务员重新获取有效签署链接。</p>
    </section>

    <template v-else-if="contract">
      <div class="notice">
        <b>客户签约页</b> <span class="ver">· 客户手机打开转发链接</span><br />
        请核对合同内容，签字确认后即生效
      </div>

      <div class="card doc-card">
        <div class="ct-doc">
          <ContractDocument :contract="contract" />
        </div>
      </div>

      <template v-if="contract.status === 'PENDING_CUSTOMER'">
        <section class="card sign-card">
          <div class="sec-title">乙方签字确认</div>
          <p class="hint">签约人：{{ contract.signerName }}，请在下方空白区域手写签名。</p>
          <SignaturePad ref="signaturePad" />
          <div class="sign-tools">
            <button class="link-btn" type="button" @click="signaturePad?.clear()">清除重签</button>
          </div>
        </section>
        <button class="btn" type="button" :disabled="submitting" @click="submit">
          {{ submitting ? '提交中…' : '确认签约' }}
        </button>
      </template>
      <div v-else class="signed-tip">
        ✓ 客户已完成签署{{ contract.status === 'ACTIVE' ? '，合同已正式成立' : '，等待我方（业务员）签署，合同尚未成立' }}
      </div>

      <p class="ct-tip">签署行为将记录时间与设备信息，用于签署核验与留档。</p>
    </template>
  </div>
</template>

<style scoped>
.customer-sign-page {
  --ink2: var(--ink-2);
  --ink3: var(--ink-3);
  --brand2: var(--brand-2);
  min-height: 100vh;
  padding: 14px 14px 30px;
  background: var(--bg);
}

.loading {
  display: flex;
  justify-content: center;
  padding: 90px 0;
}

.notice {
  background: linear-gradient(135deg, #0f172a, #334155);
  color: #fff;
  border-radius: 14px;
  padding: 14px 16px;
  font-size: 13px;
  line-height: 1.6;
  box-shadow: var(--shadow);
  margin-bottom: 12px;
}

.notice b {
  font-size: 15px;
}

.notice .ver {
  opacity: 0.85;
}

.doc-card {
  padding: 10px;
}

.doc-card .ct-doc {
  padding: 14px 12px;
  margin: 0;
  color: var(--ink-2);
  line-height: 1.7;
}

.doc-card :deep(.contract-doc) {
  padding: 0;
  background: transparent;
  box-shadow: none;
  font-size: 11px;
  line-height: 1.7;
  color: var(--ink-2);
}

.doc-card :deep(.contract-doc h1) {
  margin: 0;
  font-size: 16px;
  letter-spacing: 2px;
}

.doc-card :deep(.contract-no) {
  margin: 4px 0 12px;
  font-size: 10px;
  color: var(--ink-3);
}

.doc-card :deep(.contract-doc h2) {
  margin: 12px 0 4px;
  padding-left: 8px;
  border-left: 3px solid var(--brand);
  font-size: 11px;
  font-weight: 700;
  color: var(--ink);
}

.doc-card :deep(.party) {
  margin: 3px 0;
  padding-top: 0;
  border-top: 0;
}

.doc-card :deep(.party p),
.doc-card :deep(.paragraph) {
  margin: 4px 0;
}

.doc-card :deep(table) {
  font-size: 10px;
}

.doc-card :deep(th) {
  background: var(--brand-soft);
  color: var(--ink-2);
  font-weight: 600;
}

.doc-card :deep(th),
.doc-card :deep(td) {
  padding: 5px 4px;
}

.doc-card :deep(.amounts p) {
  margin: 4px 0;
  padding: 4px 0;
}

.doc-card :deep(.amounts .total) {
  font-size: 13px;
}

.doc-card :deep(.signatures) {
  margin-top: 16px;
  padding-top: 10px;
}

.sign-card {
  margin-top: 12px;
}

.sign-card .hint {
  margin: 0 0 8px;
}

.sign-tools {
  text-align: right;
  margin-top: 6px;
}

.link-btn {
  border: 0;
  background: transparent;
  color: var(--brand);
  font-size: 12px;
  font-family: inherit;
  padding: 0;
}

.btn:disabled {
  opacity: 0.45;
  cursor: not-allowed;
}

.signed-tip {
  background: #f0fdf4;
  border: 1px solid #bbf7d0;
  border-radius: 10px;
  padding: 12px;
  color: #15803d;
  font-size: 12px;
  line-height: 1.7;
}

.ct-tip {
  margin-top: 12px;
}

.auth-ok {
  margin-top: 56px;
  background: var(--card);
  border-radius: 16px;
  box-shadow: var(--shadow);
  padding: 36px 22px;
}

.auth-ok .big {
  font-size: 44px;
  line-height: 1.2;
  margin-bottom: 10px;
}

.auth-ok h3 {
  margin: 0 0 8px;
  font-size: 18px;
  color: var(--ink);
}

.auth-ok p {
  font-size: 12px;
  line-height: 1.8;
  color: var(--ink-2);
  margin: 0 0 10px;
}

.auth-ok .result-note {
  color: var(--ink-3);
  font-size: 11px;
  margin: 0;
}

.done-page .big {
  color: var(--ok);
}

.fail-page .big {
  font-size: 38px;
}
</style>
