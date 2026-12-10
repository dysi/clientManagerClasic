<script setup lang="ts">
import { onMounted, onUnmounted, ref, watch } from "vue";
import Button from "primevue/button";
import Card from "primevue/card";
import InputText from "primevue/inputtext";
import InputNumber from "primevue/inputnumber";
import Textarea from "primevue/textarea";
import ToggleSwitch from "primevue/toggleswitch";
import Message from "primevue/message";
import Skeleton from "primevue/skeleton";
import FormField from "../../components/FormField.vue";
import EntitySelect from "../../components/EntitySelect.vue";
import DateInput from "../../components/DateInput.vue";
import { useDraft } from "../../composables/useDraft";
import { checkCompanyId, suggestCompanyId, detail, saveRecord, type License, type LicenseInput } from "../../services/admin";
import { today } from "../../services/format";
import { ApiError } from "../../services/http";
const props = defineProps<{ id?: number; clientId?: number; clientName?: string }>();
const emit = defineEmits<{ saved: [license: License]; cancel: [] }>();
const id = props.id;
type LicenseDraft = Omit<LicenseInput, "clientId" | "companyId" | "initialActivity"> & {
  clientId: number | null;
  companyId: number | null;
  initialActivity: string | null;
};
const form = ref<LicenseDraft>({
  clientId: props.clientId ?? null,
  companyId: null,
  companyName: "",
  description: "",
  initialActivity: today(),
  lockDate: today(90),
  prePayment: true,
});
const clientName = ref(props.clientName || "");
const loading = ref(true);
const loadError = ref("");
const companyIdLocked = ref(!!id);
const companyIdError = ref("");
const checkingCompanyId = ref(false);
let validationVersion = 0;
let validationTimer: ReturnType<typeof setTimeout> | undefined;
const { error, fields, saving, save, reset, discard } = useDraft(form);
async function validateCompanyId(): Promise<boolean> {
  const version = ++validationVersion;
  const value = form.value.companyId;
  companyIdError.value = "";
  if (value == null || !Number.isSafeInteger(value) || value < 1) {
    companyIdError.value = "Ingresá un identificador entero positivo.";
    checkingCompanyId.value = false;
    return false;
  }
  checkingCompanyId.value = true;
  try {
    const result = await checkCompanyId(value, id);
    if (version !== validationVersion) return false;
    if (!result.available) {
      companyIdError.value = `El numero ${value} no se encuentra disponible: ${result.clientName} - ${result.companyName}`;
    }
    return result.available;
  } catch (failure) {
    if (version === validationVersion) {
      companyIdError.value = failure instanceof Error ? failure.message : "No se pudo comprobar el identificador.";
    }
    return false;
  } finally {
    if (version === validationVersion) checkingCompanyId.value = false;
  }
}
watch(() => form.value.companyId, () => {
  ++validationVersion;
  clearTimeout(validationTimer);
  companyIdError.value = "";
  fields.value.companyId = "";
  if (loading.value) return;
  checkingCompanyId.value = true;
  validationTimer = setTimeout(() => { void validateCompanyId(); }, 300);
}, { flush: "sync" });
onUnmounted(() => {
  ++validationVersion;
  clearTimeout(validationTimer);
});
onMounted(async () => {
  try {
    if (id) {
      const value = await detail<License>("licenses", id);
      form.value = {
        clientId: value.clientId,
        companyId: value.companyId,
        companyName: value.companyName,
        description: value.description || "",
        initialActivity: value.initialActivity,
        lockDate: value.lockDate,
        prePayment: value.prePayment,
      };
      clientName.value = value.clientName;
    } else {
      form.value.companyId = await suggestCompanyId();
      if (form.value.clientId && !clientName.value) {
        const client = await detail<{ firstname: string; lastname: string }>(
          "clients",
          form.value.clientId,
        );
        clientName.value = `${client.firstname} ${client.lastname}`;
      }
    }
    reset();
  } catch (failure) {
    loadError.value = (failure as Error).message;
  } finally {
    loading.value = false;
  }
});
async function submit() {
  clearTimeout(validationTimer);
  const result = await save(async () => {
    if (!(await validateCompanyId())) throw new ApiError(400, companyIdError.value, { companyId: companyIdError.value });
    return saveRecord<License>("licenses", form.value, id);
  });
  if (result) emit("saved", result);
}
let closing = false;
async function cancel() {
  if (saving.value || closing) return;
  closing = true;
  try {
    if (await discard()) emit("cancel");
  } finally { closing = false; }
}
defineExpose({ saving, cancel });
</script>
<template>
  <Skeleton v-if="loading" height="24rem" /><Message
    v-else-if="loadError"
    severity="error"
    >{{ loadError }}</Message
  >
  <form
    v-else
    @submit.prevent="submit"
    :aria-busy="saving"
    class="flex flex-col gap-6"
  >
    <Message v-if="error" severity="error">{{ error }}</Message>
    <Card
      ><template #title>Cliente y licencia</template
      ><template #content
        ><div class="grid gap-5 md:grid-cols-2">
          <FormField
            id="clientId"
            label="Cliente"
            required
            :error="fields.clientId"
            :hint="
              id
                ? 'El cliente de una licencia existente no se cambia desde este formulario.'
                : undefined
            "
            v-slot="field"
            ><EntitySelect
              v-model="form.clientId"
              :label="clientName"
              kind="clients"
              input-id="clientId"
              :disabled="saving || !!id"
              :invalid="field.invalid"
              :describedby="field.describedby"
          /></FormField>
          <FormField
            id="companyId"
            label="Identificador de empresa"
            required
            :error="companyIdError || fields.companyId"
            :hint="checkingCompanyId ? 'Comprobando disponibilidad…' : undefined"
            v-slot="field"
            ><div class="flex items-center gap-2"><InputNumber
              input-id="companyId"
              v-model="form.companyId"
              @input="form.companyId = typeof $event.value === 'number' ? $event.value : null"
              :use-grouping="false"
              :min="1"
              :max-fraction-digits="0"
              :max="9007199254740991"
              :disabled="saving || companyIdLocked"
              :invalid="field.invalid"
              :aria-describedby="field.describedby"
              class="min-w-0 flex-1"
              fluid
          /><Button v-if="id && companyIdLocked" type="button" icon="pi pi-pencil"
              aria-label="Editar identificador de empresa" title="Editar identificador de empresa"
              severity="secondary" text :disabled="saving" @click="companyIdLocked = false" />
            </div></FormField>
          <FormField
            id="companyName"
            label="Nombre de la Licencia"
            required
            :error="fields.companyName"
            v-slot="field"
            ><InputText
              id="companyName"
              v-model="form.companyName"
              required
              maxlength="255"
              :disabled="saving"
              :invalid="field.invalid"
              fluid
          /></FormField>
          <FormField
            id="description"
            label="Descripción"
            :error="fields.description"
            v-slot="field"
            ><Textarea
              id="description"
              v-model="form.description"
              maxlength="255"
              rows="2"
              auto-resize
              :disabled="saving"
              :invalid="field.invalid"
              fluid
          /></FormField></div></template
    ></Card>
    <Card
      ><template #title>Vigencia y modalidad</template
      ><template #content
        ><div class="grid gap-5 md:grid-cols-3">
          <FormField
            id="initialActivity"
            label="Inicio de actividades"
            required
            :error="fields.initialActivity"
            v-slot="field"
            ><DateInput
              v-model="form.initialActivity"
              input-id="initialActivity"
              required
              :disabled="saving"
              :invalid="field.invalid"
              :describedby="field.describedby"
          /></FormField>
          <FormField
            id="lockDate"
            label="Fecha de bloqueo"
            required
            :error="fields.lockDate"
            hint="La licencia vence al comenzar esta fecha."
            v-slot="field"
            ><DateInput
              v-model="form.lockDate"
              input-id="lockDate"
              required
              :disabled="saving"
              :invalid="field.invalid"
              :describedby="field.describedby"
          /></FormField>
          <FormField
            id="prePayment"
            label="Pago por adelantado"
            :error="fields.prePayment"
            hint="Desactivado corresponde a mes vencido."
            ><ToggleSwitch
              input-id="prePayment"
              v-model="form.prePayment"
              :disabled="saving"
          /></FormField></div></template
    ></Card>
    <div class="flex flex-wrap justify-end gap-3">
      <Button
        type="button"
        label="Cancelar"
        severity="secondary"
        outlined
        :disabled="saving"
        @click="cancel"
      /><Button
        type="submit"
        label="Guardar licencia"
        icon="pi pi-check"
        :loading="saving"
        :disabled="checkingCompanyId"
      />
    </div>
  </form>
</template>
