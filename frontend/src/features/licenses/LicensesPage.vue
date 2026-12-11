<script setup lang="ts">
import { onMounted, onUnmounted, ref, watch } from "vue";
import { useRoute } from "vue-router";
import Button from "primevue/button";
import Card from "primevue/card";
import Column from "primevue/column";
import DataTable from "primevue/datatable";
import Dialog from "primevue/dialog";
import Message from "primevue/message";
import Tag from "primevue/tag";
import Select from "primevue/select";
import InputNumber from "primevue/inputnumber";
import { useToast } from "primevue/usetoast";
import PageHeader from "../../components/PageHeader.vue";
import ListPaginator from "../../components/ListPaginator.vue";
import LicenseStatus from "../../components/LicenseStatus.vue";
import EntitySelect from "../../components/EntitySelect.vue";
import FormField from "../../components/FormField.vue";
import { usePagedList } from "../../composables/usePagedList";
import { useConfirmAction } from "../../composables/useConfirmAction";
import { request } from "../../services/http";
import { licenseRowClass, lockDateLabel } from "./presentation";
import type { License } from "../../services/admin";
import { clientsApi } from "../clients/api";
import LicenseEditor from "./LicenseEditor.vue";
import LicenseBatchDialog from "./LicenseBatchDialog.vue";
import { money, displayDateTime } from "../../services/format";
const route = useRoute();
const toast = useToast();
const confirm = useConfirmAction();
const status = ref("ALL");
const clientStatus = ref("ACTIVE");
const visibility = ref("VISIBLE");
const balanceState = ref("ALL");
const minDebt = ref<number | null>(null);
const reviewOnly = ref(false);
const reviewCount = ref<number | null>(null);
const reviewCountLoading = ref(false);
const reviewCountError = ref("");
let reviewCountSequence = 0;
const balanceOptions = [
  { label: "Todos", value: "ALL" },
  { label: "Con deuda", value: "DEBT" },
  { label: "Sin deuda", value: "NO_DEBT" },
  { label: "Saldo sin informar", value: "UNKNOWN" },
];
const clientStates = [
  { label: "Todos", value: "ALL" }, { label: "Activos", value: "ACTIVE" },
  { label: "Dados de baja", value: "REMOVED" },
];
const visibilityOptions = [
  { label: "Todos", value: "ALL" }, { label: "Visibles", value: "VISIBLE" },
  { label: "Ocultos", value: "HIDDEN" },
];
const acting = ref<number>();
const editingId = ref<number>();
const editor = ref<InstanceType<typeof LicenseEditor> | null>(null);
const selectionMode = ref(false);
const selected = ref<License[]>([]);
const batchSelection = ref<License[] | null>(null);
function toggleSelection() {
  selectionMode.value = !selectionMode.value;
  selected.value = [];
}
async function batchSaved(updated: License[]) {
  const byId = new Map(updated.map(license => [license.id, license]));
  rows.value = rows.value.map(row => byId.get(row.id) ?? row);
  selected.value = [];
  batchSelection.value = null;
  await refreshReviewAfterSave();
}
async function licenseSaved(license: License) {
  // Conserva página, filtros y filas: los estados calculados vienen del guardado.
  rows.value = rows.value.map(row => row.id === license.id ? license : row);
  selected.value = [];
  editingId.value = undefined;
  await refreshReviewAfterSave();
}
const initialClientId = Number(route.query.clientId);
const clientId = ref<number | null>(
  Number.isSafeInteger(initialClientId) && initialClientId > 0
    ? initialClientId
    : null,
);
const clientName = ref("");
const clientError = ref("");
const states = [
  { label: "Todas", value: "ALL" },
  { label: "Activas", value: "ACTIVE" },
  { label: "Por vencer en 15 días", value: "EXPIRING" },
  { label: "Vencidas", value: "EXPIRED" },
  { label: "Bloqueadas", value: "BLOCKED" },
];
const {
  rows,
  page,
  size,
  total,
  loading,
  error,
  search,
  paginate,
  load,
} = usePagedList<License>("/web/api/licenses", () => ({
  status: status.value,
  clientStatus: clientStatus.value,
  visibility: visibility.value,
  clientId: clientId.value,
  balanceState: balanceState.value,
  minDebt: balanceState.value === "DEBT" && minDebt.value != null ? minDebt.value.toFixed(2) : null,
  requiresReview: reviewOnly.value ? "true" : null,
}), 100);
async function loadReviewCount() {
  const sequence = ++reviewCountSequence;
  reviewCountLoading.value = true;
  reviewCountError.value = "";
  reviewCount.value = null;
  const params = new URLSearchParams({ clientStatus: clientStatus.value, visibility: visibility.value });
  if (clientId.value != null) params.set("clientId", String(clientId.value));
  try {
    const count = await request<number>(`/web/api/licenses/review-count?${params}`);
    if (sequence === reviewCountSequence) reviewCount.value = count;
  } catch (failure) {
    if (sequence === reviewCountSequence) reviewCountError.value = failure instanceof Error
      ? failure.message : "No se pudo consultar el contador de revisión.";
  } finally {
    if (sequence === reviewCountSequence) reviewCountLoading.value = false;
  }
}
watch([clientId, clientStatus, visibility], () => { void loadReviewCount(); }, { immediate: true });
onUnmounted(() => { ++reviewCountSequence; });
async function refreshReviewAfterSave() {
  await Promise.all([loadReviewCount(), reviewOnly.value ? load() : Promise.resolve()]);
}
function toggleReviewFilter() {
  reviewOnly.value = !reviewOnly.value;
  if (reviewOnly.value) {
    status.value = "ALL";
    balanceState.value = "ALL";
    minDebt.value = null;
  }
  void search();
}
function changeBalanceFilter() {
  if (balanceState.value !== "DEBT") minDebt.value = null;
  void search();
}
// Una selección nunca se traslada silenciosamente a otra búsqueda o página.
watch(loading, value => { if (value) selected.value = []; }, { flush: "sync" });
onMounted(async () => {
  const id = clientId.value;
  if (id == null) return;
  try {
    const client = await clientsApi.detail(id);
    if (clientId.value === id)
      clientName.value = `${client.firstname} ${client.lastname}`;
  } catch {
    if (clientId.value === id)
      clientError.value =
        "No se pudo cargar el nombre del cliente seleccionado. Podés buscar otro cliente o limpiar el filtro.";
  }
});
function filterClient(id: number | null) {
  if (id === clientId.value) return;
  clientId.value = id;
  clientName.value = "";
  clientError.value = "";
  void search();
}
async function changeLock(license: License) {
  if (acting.value != null) return;
  const locked = !license.locked;
  if (
    !(await confirm(
      `¿${locked ? "Bloquear" : "Desbloquear"} la licencia de ${license.companyName}?`,
    ))
  )
    return;
  acting.value = license.id;
  error.value = "";
  try {
    await request(`/web/api/licenses/${license.id}/lock`, {
      method: "PUT",
      body: JSON.stringify({ locked }),
    });
    toast.add({
      severity: "success",
      summary: "Licencia actualizada",
      life: 3500,
    });
    await Promise.all([load(), loadReviewCount()]);
  } catch (failure) {
    error.value = (failure as Error).message;
  } finally {
    acting.value = undefined;
  }
}
async function changeVisibility(license: License) {
  if (acting.value != null) return;
  const hidden = !license.hidden;
  if (!(await confirm(`¿${hidden ? "Ocultar" : "Hacer visible"} la licencia de ${license.companyName}?${hidden ? " Dejará de aparecer en el portal y en el listado de visibles." : ""}`))) return;
  acting.value = license.id;
  error.value = "";
  try {
    await request(`/web/api/licenses/${license.id}/visibility`, { method: "PUT", body: JSON.stringify({ hidden }) });
    await Promise.all([load(), loadReviewCount()]);
    toast.add({ severity: "success", summary: "Visibilidad actualizada", life: 3500 });
  } catch (failure) {
    error.value = failure instanceof Error ? failure.message : "No se pudo actualizar la visibilidad.";
  } finally { acting.value = undefined; }
}
</script>
<template>
  <PageHeader
    title="Licencias"
    description="Empresas, vigencias y control de acceso de AngryBox."
    ><Button
      as="router-link"
      :to="{ path: '/licenses/new', query: clientId ? { clientId } : {} }"
      label="Nueva licencia"
      icon="pi pi-plus"
  /></PageHeader>
  <Message v-if="clientError" severity="warn" class="mb-4">{{
    clientError
  }}</Message>
  <Message v-if="error" severity="error" class="mb-4">{{ error }}</Message>
  <Message v-if="reviewCountError" severity="error" class="mb-4">
    No se pudo actualizar la alerta: {{ reviewCountError }}
    <Button type="button" label="Reintentar" size="small" text :loading="reviewCountLoading" @click="loadReviewCount" />
  </Message>
  <Card
    ><template #content>
      <div class="mb-4 grid items-start gap-3 sm:grid-cols-2 xl:grid-cols-5">
          <FormField
            id="license-client-filter"
            label="Cliente"
          >
            <div class="flex items-center gap-2">
            <div class="min-w-0 flex-1">
            <EntitySelect
              :model-value="clientId"
              :label="clientName"
              kind="clients"
              input-id="license-client-filter"
              @update:model-value="filterClient"
            />
            </div>
          <Button
            v-if="clientId"
            type="button"
            aria-label="Limpiar cliente"
            title="Limpiar cliente"
            icon="pi pi-filter-slash"
            text
            severity="secondary"
            @click="filterClient(null)"
          />
            </div>
          </FormField>
          <FormField id="license-client-status" label="Estado Cliente">
            <Select aria-label="Estado Cliente" input-id="license-client-status" v-model="clientStatus" :options="clientStates"
              option-label="label" option-value="value" fluid @change="search" />
          </FormField>
          <FormField id="license-visibility" label="Visibilidad">
            <Select aria-label="Visibilidad" input-id="license-visibility" v-model="visibility" :options="visibilityOptions"
              option-label="label" option-value="value" fluid @change="search" />
          </FormField>
          <FormField id="license-status-filter" label="Estado">
            <Select
              input-id="license-status-filter"
              :disabled="reviewOnly"
              v-model="status"
              :options="states"
              option-label="label"
              option-value="value"
              aria-label="Estado de licencia"
              fluid
              @change="search"
          /></FormField>
            <FormField id="license-balance-filter" label="Deuda del cliente">
              <Select input-id="license-balance-filter" v-model="balanceState" :options="balanceOptions"
                :disabled="reviewOnly"
                aria-label="Deuda del cliente" option-label="label" option-value="value" fluid @change="changeBalanceFilter" />
            </FormField>
            <FormField v-if="balanceState === 'DEBT'" id="license-min-debt" label="Deuda mayor a"
              hint="Opcional. Excluye deudas iguales o menores al importe." v-slot="field">
              <InputNumber v-model="minDebt" input-id="license-min-debt" mode="currency" currency="ARS" locale="es-AR"
                :min="0" :max="999999999999.99" :min-fraction-digits="2" :max-fraction-digits="2"
                placeholder="Cualquier deuda positiva" :aria-describedby="field.describedby" fluid
                @blur="search" @keydown.enter.prevent="search" />
            </FormField>
      </div>
      <div class="mb-4 flex flex-wrap items-center gap-3">
        <Button type="button" :label="`Requieren revisión (${reviewCount ?? '—'})`"
          icon="pi pi-exclamation-triangle" :severity="reviewCount != null && reviewCount > 0 ? 'danger' : 'secondary'"
          :outlined="!reviewOnly" :aria-pressed="reviewOnly" :loading="reviewCountLoading"
          :disabled="loading || acting != null" @click="toggleReviewFilter" />
        <p v-if="reviewOnly" class="w-full text-sm text-muted-color" role="status">
          Mostrando licencias vencidas o por vencer en 15 días, sin bloqueo forzado y con saldo informado sin deuda.
          Revisá la fecha de sincronización del saldo antes de extender la vigencia.
        </p>
        <Button type="button" :label="selectionMode ? 'Cancelar selección' : 'Seleccionar licencias'"
          icon="pi pi-check-square" severity="secondary" outlined :disabled="loading || acting != null"
          @click="toggleSelection" />
        <template v-if="selectionMode">
          <span class="text-sm" role="status">{{ selected.length }} seleccionadas de {{ rows.length }} en esta página</span>
          <Button type="button" label="Modificar seleccionados" icon="pi pi-pencil"
            :disabled="!selected.length || loading || acting != null"
            @click="batchSelection = selected.map(license => ({ ...license }))" />
          <p class="w-full text-sm text-muted-color">La casilla de la cabecera selecciona todas las licencias de esta página. Cambiar de búsqueda o página limpia la selección.</p>
        </template>
      </div>
      <div class="min-w-0 overflow-x-auto">
      <DataTable
        v-model:selection="selected"
        :value="rows"
        :loading="loading"
        data-key="id"
        row-hover
        :row-class="licenseRowClass"
        striped-rows
        scrollable
      >
        <template #empty
          >No se encontraron licencias con estos filtros.</template
        >
        <Column v-if="selectionMode" selection-mode="multiple" header-style="width: 3rem" />
        <Column header="Licencia"
          ><template #body="{ data }"
            ><span class="font-medium">{{ data.companyName }}</span>
            <p v-if="data.description" class="mt-1 max-w-md whitespace-pre-line break-words text-sm text-muted-color">{{ data.description }}</p>
            <p class="mt-1 text-sm text-muted-color">
              Empresa #{{ data.companyId }} ·
              <RouterLink
                :to="`/clients/${data.clientId}`"
                class="text-primary underline"
                :aria-label="`Ver cliente ${data.clientName}`"
              >{{ data.clientName }}</RouterLink>
            </p>
            <p v-if="data.clientRemoved" class="mt-1 text-sm font-medium text-red-700 dark:text-red-300">Cliente dado de baja: bloqueo indirecto de la licencia.</p>
            <p v-if="data.hidden" class="mt-1 text-sm text-muted-color">Oculta en el portal</p></template
          ></Column
        >
        <Column header="Fecha de bloqueo"
          ><template #body="{ data }"
            ><span>{{ lockDateLabel(data) }}</span>
            <p class="mt-1 text-sm text-muted-color">
              {{ data.prePayment ? "Pago adelantado" : "Mes vencido" }}
            </p></template
          ></Column
        >
        <Column header="Estado"
          ><template #body="{ data }"
            ><LicenseStatus :status="data.status" />
            <div v-if="data.requiresReview" class="mt-1"><Tag value="Requiere revisión" severity="warn" /></div>
            <div class="mt-2 text-sm">
              <template v-if="data.clientBalance != null">
                <p :aria-label="`Saldo del cliente: ${money(data.clientBalance)}`" class="whitespace-nowrap font-medium">{{ money(data.clientBalance) }}</p>
                <Tag v-if="data.clientBalance < 0" value="Saldo a favor" severity="success" class="mt-1" />
                <p class="mt-1 text-xs text-muted-color">Saldo al {{ displayDateTime(data.balanceSynchronizedAt) }}</p>
              </template>
              <p v-else class="text-muted-color">Saldo sin informar</p>
            </div></template
        ></Column>
        <Column header="Acciones"
          ><template #body="{ data }"
            ><div class="flex flex-wrap gap-1">
              <Button
                type="button"
                @click="editingId = data.id"
                label="Editar"
                icon="pi pi-pencil"
                text
                size="small"
              /><Button
                as="router-link"
                :to="{
                  path: '/payments',
                  query: { licenseId: data.id, companyName: data.companyName },
                }"
                label="Pagos"
                icon="pi pi-wallet"
                text
                size="small"
              /><Button as="router-link" :to="{ path: '/license-query-log', query: { companyId: data.companyId } }"
                label="Bitácora" icon="pi pi-history" text size="small"
              /><Button
                :label="data.locked ? 'Desbloquear' : 'Bloquear'"
                :severity="data.locked ? 'secondary' : 'danger'"
                text
                size="small"
                :loading="acting === data.id"
                :disabled="acting != null"
                @click="changeLock(data)"
              /><Button v-if="data.locked || data.hidden" type="button"
                :label="data.hidden ? 'Hacer visible' : 'Ocultar'" :icon="data.hidden ? 'pi pi-eye' : 'pi pi-eye-slash'"
                text size="small" :loading="acting === data.id" :disabled="acting != null"
                @click="changeVisibility(data)" /></div></template
        ></Column> </DataTable
      ></div><ListPaginator
        :page="page"
        :size="size"
        :total="total"
        :page-sizes="[25, 50, 100, 200]"
        @change="paginate"
      /> </template
  ></Card>
  <Dialog v-if="editingId != null" :visible="true" modal header="Editar licencia"
    class="w-[min(64rem,calc(100vw-2rem))]" :draggable="false"
    :closable="!editor?.saving" :close-on-escape="!editor?.saving"
    @update:visible="!$event && editor?.cancel()">
    <LicenseEditor :key="editingId" ref="editor" :id="editingId"
      @saved="licenseSaved" @cancel="editingId = undefined" />
  </Dialog>
  <LicenseBatchDialog v-if="batchSelection" :licenses="batchSelection"
    @close="batchSelection = null" @saved="batchSaved" />
</template>
