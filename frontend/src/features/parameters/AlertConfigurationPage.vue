<script setup lang="ts">
import { onMounted, ref } from "vue";
import Button from "primevue/button";
import Card from "primevue/card";
import InputNumber from "primevue/inputnumber";
import Message from "primevue/message";
import Skeleton from "primevue/skeleton";
import PageHeader from "../../components/PageHeader.vue";
import FormField from "../../components/FormField.vue";
import { useDraft } from "../../composables/useDraft";
import { request } from "../../services/http";
import type { AlertConfiguration } from "../../services/parameters";

const form = ref<AlertConfiguration>({ licenciaAvisoVencimientoDias: 10 });
const loading = ref(true);
const loadError = ref("");
const { saving, error, fields, save, reset } = useDraft(form);
async function load() {
  loading.value = true;
  loadError.value = "";
  try {
    form.value = await request<AlertConfiguration>("/web/api/parameters/alerts");
    reset();
  } catch (failure) {
    loadError.value = failure instanceof Error ? failure.message : "No se pudo cargar la configuración.";
  } finally {
    loading.value = false;
  }
}
async function submit() {
  const days = form.value.licenciaAvisoVencimientoDias;
  if (days === null || !Number.isInteger(days) || days < 0 || days > 2147483647) {
    error.value = "Ingresá una cantidad entera de días mayor o igual a cero.";
    return;
  }
  await save(async () => {
    form.value = await request<AlertConfiguration>("/web/api/parameters/alerts", {
      method: "PUT", body: JSON.stringify(form.value),
    });
  });
}
onMounted(load);
</script>
<template>
  <PageHeader title="Configuración de alertas" description="Configuración global para las instancias actualizadas de Angrybox." />
  <Button as="router-link" to="/parameters" label="Volver a parámetros" icon="pi pi-arrow-left" text class="mb-4" />
  <Card>
    <template #title>Vencimiento de licencia</template>
    <template #content>
      <Skeleton v-if="loading" height="8rem" />
      <div v-else-if="loadError" class="flex flex-col gap-4">
        <Message severity="error">{{ loadError }}</Message>
        <Button label="Reintentar" icon="pi pi-refresh" @click="load" />
      </div>
      <form v-else class="flex max-w-xl flex-col gap-5" @submit.prevent="submit">
        <Message v-if="error" severity="error">{{ error }}</Message>
        <FormField id="license-notice-days" label="Días de anticipación" required
          :error="fields.licenciaAvisoVencimientoDias"
          hint="Se muestra el aviso cuando faltan esta cantidad de días o menos. Valor inicial: 10. Cero: avisar al vencer.">
          <template #default="{ invalid, describedby }">
            <InputNumber v-model="form.licenciaAvisoVencimientoDias" input-id="license-notice-days"
              :min="0" :max="2147483647" :max-fraction-digits="0" :use-grouping="false" :invalid="invalid"
              :aria-describedby="describedby" :disabled="saving" fluid />
          </template>
        </FormField>
        <p class="text-sm text-muted-color">El cambio llega a cada instancia en su próxima consulta de licencia. Las extensiones activas por pagos pendientes mantienen su regla de ocultar el aviso.</p>
        <Button type="submit" label="Guardar configuración" icon="pi pi-save" :loading="saving" :disabled="saving" />
      </form>
    </template>
  </Card>
</template>
