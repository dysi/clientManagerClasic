<script setup lang="ts">
import Button from "primevue/button";
import Card from "primevue/card";
import PageHeader from "../../components/PageHeader.vue";
</script>
<template>
  <PageHeader title="Parámetros" description="Configurá bancos, cuentas destinatarias y alertas para tus clientes." />
  <div class="grid gap-6 md:grid-cols-2">
    <Card><template #title>Bancos</template><template #content>
      <p class="mb-5 text-muted-color">Administrá los bancos y su disponibilidad.</p>
      <Button as="router-link" to="/parameters/banks" label="Administrar bancos" icon="pi pi-building-columns" />
    </template></Card>
    <Card><template #title>Cuentas bancarias</template><template #content>
      <p class="mb-5 text-muted-color">Administrá titulares, CBU y alias. Desactivá las cuentas que ya no reciban transferencias.</p>
      <Button as="router-link" to="/parameters/bank-accounts" label="Administrar cuentas" icon="pi pi-wallet" />
    </template></Card>
    <Card><template #title>Configuración de alertas</template><template #content>
      <p class="mb-5 text-muted-color">Definí con cuántos días de anticipación se avisa el vencimiento de la licencia en Angrybox.</p>
      <Button as="router-link" to="/parameters/alerts" label="Configurar alertas" icon="pi pi-bell" />
    </template></Card>
  </div>
</template>
