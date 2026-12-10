<script setup lang="ts">
import { displayDateTime, money } from "../../services/format";
import type { ReviewDetail } from "./review";
defineProps<{ detail: ReviewDetail }>();
</script>

<template>
  <section class="min-w-0 rounded-border bg-emphasis p-3 text-sm" aria-label="Cliente y deuda actual">
    <dl class="grid gap-2 sm:grid-cols-2">
      <div class="min-w-0"><dt class="text-xs text-muted-color">Cliente</dt><dd class="break-words font-medium">{{ detail.payment.clientName }}</dd></div>
      <div><dt class="text-xs text-muted-color">Deuda actual del cliente</dt><dd class="font-medium">{{ detail.clientBalance == null ? 'Sin información' : detail.clientBalance > 0 ? money(detail.clientBalance) : 'Sin deuda' }}</dd>
        <p v-if="detail.clientBalance != null && detail.clientBalance < 0">Saldo a favor: {{ money(Math.abs(detail.clientBalance)) }}</p>
      </div>
    </dl>
    <p v-if="detail.clientBalance != null" class="mt-2 text-xs text-muted-color">Informado por AngryBox: {{ displayDateTime(detail.balanceSynchronizedAt) }}.</p>
    <p class="mt-1 text-xs text-muted-color">Aprobar no actualiza esta deuda. Puede incluir pagos ya sincronizados.</p>
  </section>
</template>
