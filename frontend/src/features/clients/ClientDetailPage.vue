<script setup lang="ts">
import { money, displayDateTime } from "../../services/format";
import { ref, onMounted } from "vue";
import { useRoute } from "vue-router";
import Button from "primevue/button";
import Card from "primevue/card";
import Message from "primevue/message";
import Skeleton from "primevue/skeleton";
import Tag from "primevue/tag";
import PageHeader from "../../components/PageHeader.vue";
import { clientsApi, type Client } from "./api";
const route = useRoute();
const client = ref<Client>();
const error = ref("");
onMounted(async () => {
  try {
    client.value = await clientsApi.detail(Number(route.params.id));
  } catch (failure) {
    error.value = (failure as Error).message;
  }
});
</script>
<template>
  <Message v-if="error" severity="error">{{ error }}</Message>
  <template v-else-if="client">
    <PageHeader
      :title="`${client.firstname} ${client.lastname}`"
      :description="`Cliente #${client.id}`"
      ><Button
        as="router-link"
        to="/clients"
        label="Volver a clientes"
        text /><Button
        as="router-link"
        :to="`/clients/${client.id}/edit`"
        label="Editar datos"
        icon="pi pi-pencil"
    /></PageHeader>
    <Message v-if="client.portalUserMissing" severity="warn" :closable="false" class="mb-5">
      Este cliente no tiene una cuenta de referencia para ingresar por DNI/CUIT. Vinculá una cuenta habilitada desde Usuarios.
    </Message>
    <div class="grid gap-6 lg:grid-cols-3">
      <Card class="lg:col-span-2"
        ><template #title>Contacto e identificación</template
        ><template #content
          ><dl class="grid gap-6 py-2 sm:grid-cols-2">
            <div><dt class="text-sm text-muted-color">Razón social</dt>
              <dd class="mt-2 break-words">{{ client.legalName || "Sin registrar" }}</dd></div>
            <div><dt class="text-sm text-muted-color">Nombre de fantasía</dt>
              <dd class="mt-2 break-words">{{ client.tradeName || "Sin registrar" }}</dd></div>
            <div><dt class="text-sm text-muted-color">Código externo</dt>
              <dd class="mt-2 break-all">{{ client.externalCode || "Sin registrar" }}</dd></div>
            <div><dt class="text-sm text-muted-color">DNI</dt>
              <dd class="mt-2">{{ client.dni || "Sin DNI registrado" }}</dd></div>
            <div>
              <dt class="text-sm text-muted-color">Correo electrónico</dt>
              <dd class="mt-2 break-all">
                {{ client.email || "Sin correo registrado" }}
              </dd>
            </div>
            <div>
              <dt class="text-sm text-muted-color">Teléfono</dt>
              <dd class="mt-2">
                {{ client.phone || "Sin teléfono registrado" }}
              </dd>
            </div>
            <div>
              <dt class="text-sm text-muted-color">CUIL / CUIT</dt>
              <dd class="mt-2">
                {{ client.cuil || "Sin identificación registrada" }}
              </dd>
            </div>
            <div>
              <dt class="text-sm text-muted-color">Usuarios vinculados</dt>
              <dd class="mt-2">
                <RouterLink :to="{ path: '/users', query: { clientId: client.id } }" class="text-primary hover:underline">
                  {{ client.userCount }} {{ client.userCount === 1 ? 'cuenta' : 'cuentas' }} · Ver usuarios
                </RouterLink>
                <p class="mt-2 text-sm text-muted-color">Referencia del acceso por DNI/CUIT: {{ client.username }}</p>
              </dd>
            </div>
<div v-if="client.street"><dt class="text-sm text-muted-color">Calle</dt><dd class="mt-2 whitespace-pre-wrap break-words">{{ client.street }}</dd></div>
<div v-if="client.streetNumber"><dt class="text-sm text-muted-color">Número</dt><dd class="mt-2 whitespace-pre-wrap break-words">{{ client.streetNumber }}</dd></div>
<div v-if="client.addressComplement"><dt class="text-sm text-muted-color">Interior / Piso / Departamento / Oficina</dt><dd class="mt-2 whitespace-pre-wrap break-words">{{ client.addressComplement }}</dd></div>
<div v-if="client.neighborhood"><dt class="text-sm text-muted-color">Barrio / Sector</dt><dd class="mt-2 whitespace-pre-wrap break-words">{{ client.neighborhood }}</dd></div>
<div v-if="client.city"><dt class="text-sm text-muted-color">Ciudad / Localidad</dt><dd class="mt-2 whitespace-pre-wrap break-words">{{ client.city }}</dd></div>
<div v-if="client.countryName"><dt class="text-sm text-muted-color">País</dt><dd class="mt-2 whitespace-pre-wrap break-words">{{ client.countryName }}</dd></div>
<div v-if="client.provinceName"><dt class="text-sm text-muted-color">Provincia</dt><dd class="mt-2 whitespace-pre-wrap break-words">{{ client.provinceName }}</dd></div>
<div v-if="client.postalCode"><dt class="text-sm text-muted-color">Código postal</dt><dd class="mt-2 whitespace-pre-wrap break-words">{{ client.postalCode }}</dd></div>
<div v-if="client.observations"><dt class="text-sm text-muted-color">Observaciones</dt><dd class="mt-2 whitespace-pre-wrap break-words">{{ client.observations }}</dd></div>
          </dl></template
        ></Card
      >
      <Card
        ><template #title>Gestión del cliente</template
        ><template #content
          ><div class="flex flex-col gap-4">
            <p class="text-muted-color">
              Cada operación tiene su espacio, con el cliente ya seleccionado.
            </p>
            <Button
              as="router-link"
              :to="{ path: '/licenses', query: { clientId: client.id } }"
              label="Ver licencias"
              icon="pi pi-key"
              outlined
            /><Button
              as="router-link"
              :to="{
                path: '/licenses/new',
                query: {
                  clientId: client.id,
                  clientName: `${client.firstname} ${client.lastname}`,
                },
              }"
              label="Nueva licencia"
              icon="pi pi-plus"
            /><Button
              as="router-link"
              :to="{ path: '/users', query: { clientId: client.id } }"
              label="Ver usuarios vinculados"
              icon="pi pi-users"
              text
            /><Button
              as="router-link"
              :to="{ path: '/users/new', query: { clientId: client.id } }"
              label="Nuevo usuario"
              icon="pi pi-user-plus"
              outlined
            /></div></template
      ></Card>
      <Card class="lg:col-span-3">
        <template #title>Deuda y saldo del cliente</template>
        <template #content>
          <div v-if="client.accountBalance" class="grid min-w-0 gap-6 py-2 text-left sm:grid-cols-2 sm:items-center">
            <div class="flex min-w-0 flex-col items-start gap-3">
              <Tag
                :value="client.accountBalance.amount > 0 ? 'Deuda pendiente' : client.accountBalance.amount < 0 ? 'Saldo a favor' : 'Sin deuda'"
                :severity="client.accountBalance.amount > 0 ? 'danger' : client.accountBalance.amount < 0 ? 'success' : 'secondary'"
              />
              <p
                class="max-w-full text-4xl font-bold tabular-nums [overflow-wrap:anywhere] sm:text-5xl"
                :class="client.accountBalance.amount > 0 ? 'text-red-600 dark:text-red-400' : client.accountBalance.amount < 0 ? 'text-green-700 dark:text-green-400' : 'text-muted-color'"
              >{{ money(Math.abs(client.accountBalance.amount)) }}</p>
              <p class="text-sm text-muted-color">{{ client.accountBalance.currency }} · {{ client.accountBalance.amount > 0 ? 'Importe que debe el cliente' : client.accountBalance.amount < 0 ? 'Importe a favor del cliente' : 'Sin deuda ni saldo a favor' }}</p>
            </div>
            <dl class="min-w-0 text-sm text-muted-color">
              <div><dt>Última sincronización</dt>
                <dd class="mt-1">{{ displayDateTime(client.accountBalance.synchronizedAt) }}</dd></div>
            </dl>
          </div>
          <p v-else class="text-muted-color">Sin informar: no hay información de saldo para este cliente.</p>
          <p class="mt-4 text-sm text-muted-color">Saldo informado por el sistema externo, de solo lectura. Los pagos presentados o aprobados no actualizan este saldo automáticamente.</p>
        </template>
      </Card>
    </div> </template
  ><Skeleton v-else height="20rem" />
</template>
