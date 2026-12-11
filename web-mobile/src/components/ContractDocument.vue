<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { fetchPublicCompany } from '@/api/settings'
import type { CompanySettings, ContractView, PublicContractView } from '@/types/api'

const props = defineProps<{ contract: ContractView | PublicContractView }>()
const remoteCompany = ref<CompanySettings | null>(null)

const contractNo = computed(() => props.contract.contractNo)
const quoteNo = computed(() => 'quoteNo' in props.contract ? props.contract.quoteNo : undefined)
const signDate = computed(() => 'salesSignedAt' in props.contract
  ? props.contract.salesSignedAt || props.contract.createdAt
  : props.contract.createdAt)
const amounts = computed(() => props.contract.amounts)
const signerIdCard = computed(() => 'signerIdCard' in props.contract
  ? props.contract.signerIdCard
  : props.contract.signerIdCardMasked)
const company = computed(() => 'companyName' in props.contract ? {
  name: props.contract.companyName,
  phone: props.contract.companyPhone,
  address: props.contract.companyAddress
} : remoteCompany.value || {
  name: '淄博安付信息技术有限公司',
  phone: '18653302264',
  address: '山东省淄博市桓台县天齐创新创业中心16栋123室'
})

onMounted(() => {
  if (!('companyName' in props.contract)) {
    fetchPublicCompany().then(value => { remoteCompany.value = value }).catch(() => undefined)
  }
})

function money(value?: number) {
  return `¥${Number(value || 0).toLocaleString('zh-CN', { minimumFractionDigits: 2 })}`
}

function date(value?: string) {
  return value ? new Date(value).toLocaleDateString('zh-CN') : '-'
}
</script>

<template>
  <article class="contract-doc">
    <h1>软硬件销售合同</h1>
    <p class="contract-no">合同编号：{{ contractNo }}</p>

    <div class="party">
      <p><strong>甲方（销售方）：</strong>{{ company.name }}</p>
      <p><strong>联系方式：</strong>{{ company.phone }}　<strong>通讯地址：</strong>{{ company.address }}</p>
      <p><strong>乙方（购买方）：</strong>{{ contract.signerName }}（客户）</p>
      <p><strong>身份证号码：</strong>{{ signerIdCard || '-' }}</p>
      <p><strong>联系方式：</strong>{{ contract.signerPhone }}　<strong>通讯地址：</strong>{{ contract.signerAddress }}</p>
    </div>

    <p class="paragraph">根据《中华人民共和国民法典》及相关法律法规，就乙方向甲方购买软件及硬件产品事宜，双方经协商一致订立本合同。</p>

    <h2>一、产品名称及价格{{ quoteNo ? `（来源报价单 ${quoteNo}）` : '' }}</h2>
    <table>
      <thead><tr><th>产品</th><th>数量</th><th>单价</th><th>小计</th></tr></thead>
      <tbody>
        <tr v-for="item in contract.items" :key="`${item.productName}-${item.id || item.qty}`">
          <td>{{ item.productName }}<small>{{ [item.brand, item.model].filter(Boolean).join(' · ') }}</small></td>
          <td>{{ item.qty }} {{ item.unit || '件' }}</td>
          <td>{{ money(item.salePrice) }}</td>
          <td>{{ money(item.lineAmount) }}</td>
        </tr>
      </tbody>
    </table>
    <div v-if="amounts" class="amounts">
      <p v-if="amounts.vasMeAmount > 0"><span>增值服务（付费给我）</span><strong>{{ money(amounts.vasMeAmount) }}</strong></p>
      <p v-if="amounts.vasSelfAmount > 0"><span>客户自行购买（不计入）</span><strong>{{ money(amounts.vasSelfAmount) }}</strong></p>
      <p v-if="amounts.discountAmount > 0"><span>优惠金额</span><strong>-{{ money(amounts.discountAmount) }}</strong></p>
      <p class="total"><span>合同总金额</span><strong>{{ money(contract.totalAmount) }}</strong></p>
    </div>

    <h2>二、付款方式</h2>
    <p class="paragraph">
      {{ contract.payType ? `双方约定收款方式为${contract.payType}，约定金额 ${money(contract.payAmount)}。` : '本合同暂不约定收款金额。' }}
      收款由双方按线下财务流程处理，本系统不记录收款流水。
    </p>

    <h2>三、交付及验收</h2>
    <p class="paragraph">硬件交付时乙方应核对品牌、型号、数量及外观；软件产品自甲方开通使用权限时视为交付。具体交付时间由双方另行协商并通知。</p>

    <h2>四、双方声明与保证</h2>
    <p class="paragraph">乙方保证所填实名及联系信息真实有效，并合法合规使用产品；甲方保证有权销售本合同项下产品。</p>

    <h2>五、服务与支持</h2>
    <p class="paragraph">甲方按产品说明提供远程技术支持与缺陷修复。硬件质保、软件服务期限及增值服务以产品明细和双方约定为准。</p>

    <h2>六、知识产权及保密</h2>
    <p class="paragraph">软件知识产权归甲方或合作方所有，乙方仅享有自身经营所需的使用权。双方对履约过程中知悉的商业及技术资料负有保密义务。</p>

    <h2>七、违约责任</h2>
    <p class="paragraph">任何一方违反合同约定，应依法承担相应责任。因不可抗力导致无法履约的，双方应及时协商处理。</p>

    <h2>八、争议解决及其他</h2>
    <p class="paragraph">争议由双方友好协商解决，协商不成的，提交甲方住所地有管辖权的人民法院处理。本合同一式两份，自双方签署之日起生效。</p>

    <div class="signatures">
      <div>甲方（盖章）：{{ company.name }}</div>
      <div>乙方（签字）：{{ contract.signerName }}</div>
    </div>
    <p class="sign-date">签订日期：{{ date(signDate) }}</p>
    <p class="privacy-note">其他履约事项由双方另行约定，本系统仅记录合同与签署状态。</p>
  </article>
</template>

<style scoped>
.contract-doc {
  background: #fff;
  color: #172033;
  padding: 20px 16px;
  font-size: 12px;
  line-height: 1.75;
}

.contract-doc h1 {
  margin: 0;
  text-align: center;
  font-size: 21px;
  letter-spacing: 4px;
}

.contract-no {
  text-align: center;
  color: #64748b;
  margin: 8px 0 18px;
}

.party {
  border-top: 1px solid #e2e8f0;
  padding-top: 10px;
}

.party p,
.paragraph {
  margin: 7px 0;
}

.contract-doc h2 {
  font-size: 13px;
  margin: 16px 0 7px;
}

table {
  width: 100%;
  border-collapse: collapse;
  font-size: 11px;
}

th,
td {
  border: 1px solid #e2e8f0;
  padding: 7px 5px;
  text-align: right;
}

th:first-child,
td:first-child {
  text-align: left;
}

td small {
  display: block;
  color: #94a3b8;
}

.amounts p {
  display: flex;
  justify-content: space-between;
  margin: 6px 0;
}

.amounts .total {
  color: #eb5e17;
  border-top: 1px solid #fed7aa;
  padding-top: 8px;
  font-size: 14px;
}

.signatures {
  display: flex;
  justify-content: space-between;
  gap: 20px;
  margin-top: 24px;
  padding-top: 14px;
  border-top: 1px dashed #cbd5e1;
}

.sign-date {
  text-align: right;
  color: #64748b;
}

.privacy-note {
  margin-top: 14px;
  color: #94a3b8;
  font-size: 10px;
}
</style>
