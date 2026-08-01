<template>
  <section class="checkout-step">
    <h2>Secure payment</h2>
    <p v-if="intent">{{ intent.currency }} {{ intent.amount }} · {{ intent.state }}</p>
    <p v-if="message">{{ message }}</p>
    <button class="btn btn-primary" :disabled="loading || completed" @click="startPayment">
      {{ loading ? 'Preparing checkout…' : completed ? 'Payment verified' : 'Continue to secure checkout' }}
    </button>
    <button class="btn btn-outline" :disabled="loading" @click="refresh">Refresh payment status</button>
  </section>
</template>

<script lang="ts">
import { computed, defineComponent, ref } from 'vue'
import { useOnboardingStore } from '@/stores/onboardingStore'
import { getCurrentOnboarding, initiateOnboardingPayment } from '@/services/onboardingService'

declare global { interface Window { Razorpay?: new (options: Record<string, unknown>) => { open: () => void } } }

export default defineComponent({
  emits: ['validated'],
  setup(_, { emit }) {
    const store = useOnboardingStore()
    const loading = ref(false)
    const message = ref('Payment completion is confirmed only by the provider webhook.')
    const intent = computed(() => store.paymentIntent)
    const completed = computed(() => intent.value?.state === 'PAYMENT_COMPLETED')
    const refresh = async () => {
      const response = await getCurrentOnboarding()
      store.applyAuthoritativeStatus(response.data)
      emit('validated', store.paymentIntent?.state === 'PAYMENT_COMPLETED')
    }
    const loadCheckout = () => new Promise<void>((resolve, reject) => {
      if (window.Razorpay) return resolve()
      const script = document.createElement('script'); script.src = 'https://checkout.razorpay.com/v1/checkout.js'
      script.onload = () => resolve(); script.onerror = () => reject(new Error('Checkout could not be loaded')); document.head.appendChild(script)
    })
    const startPayment = async () => {
      if (!store.sessionId || store.onboardingVersion == null) return
      loading.value = true
      try {
        const response = await initiateOnboardingPayment(store.sessionId, store.paymentKeyForCurrentIntent(), store.onboardingVersion)
        store.paymentIntent = response.data
        await store.saveProgress()
        await loadCheckout()
        if (!window.Razorpay || !response.data.providerOrderId || !response.data.checkoutKey) throw new Error('Provider checkout is unavailable')
        new window.Razorpay({ key: response.data.checkoutKey, order_id: response.data.providerOrderId,
          amount: Math.round(response.data.amount * 100), currency: response.data.currency,
          handler: async () => { message.value = 'Payment received by provider; awaiting verified confirmation.'; await refresh() },
          modal: { ondismiss: () => { message.value = 'Checkout closed. You can safely resume or retry.' } }
        }).open()
      } catch (error: any) { message.value = error.response?.data?.message || error.message || 'Payment initiation failed' }
      finally { loading.value = false }
    }
    return { intent, loading, completed, message, startPayment, refresh }
  }
})
</script>
