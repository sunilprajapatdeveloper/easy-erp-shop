<template>
    <OnboardingLayout :current-step="currentStep" :steps="steps" :can-continue="canContinue"
        :can-skip="canSkipCurrentStep" :show-back-button="showBackButton" @continue="handleContinue" @back="handleBack"
        @skip="handleSkip">
        <!-- Step 1: Email Verification -->
        <div v-if="currentStep === 1">
            <EmailVerification ref="emailVerificationRef" @validated="handleEmailVerified" />
        </div>

        <!-- Step 2: Company Setup -->
        <div v-else-if="currentStep === 2">
            <CompanySetupStep ref="companyRef" @validated="handleCompanyValidated" @created="handleCompanyCreated" />
        </div>

        <!-- Step 3: Signup (user details) -->
        <div v-else-if="currentStep === 3">
            <SignupStep ref="signupRef" @validated="handleSignupValidated" @created="handleUserCreated" />
        </div>

        <!-- Step 4: Plans Selection -->
        <div v-else-if="currentStep === 4">
            <PlansStep ref="plansRef" @selected="handlePlanSelected" />
        </div>

        <div v-else-if="currentStep === 5 && paymentRequired">
            <CheckoutStep @validated="handlePaymentValidated" />
        </div>

        <div v-else class="onboarding-pending">
            Your plan decision has been saved. The next onboarding stage is not enabled in this release.
        </div>
    </OnboardingLayout>
</template>

<script lang="ts">
import { defineComponent, ref, computed, onMounted, watch } from 'vue'
import { useOnboardingStore } from '@/stores/onboardingStore'
import OnboardingLayout from '@/components/Layouts/OnboardingLayout.vue'
import EmailVerification from './EmailVerification.vue'
import SignupStep from './SignupStep.vue'
import CompanySetupStep from './CompanySetup.vue'
import PlansStep from './PlansPage.vue'
import CheckoutStep from './CheckoutStep.vue'

export default defineComponent({
    name: 'SetupWizard',
    components: {
        OnboardingLayout,
        EmailVerification,
        SignupStep,
        CompanySetupStep,
        PlansStep,
        CheckoutStep,
    },
    setup() {
        const onboardingStore = useOnboardingStore()

        // Refs to child components
        const emailVerificationRef = ref<InstanceType<typeof EmailVerification>>()
        const signupRef = ref<InstanceType<typeof SignupStep>>()
        const companyRef = ref<InstanceType<typeof CompanySetupStep>>()
        const plansRef = ref<InstanceType<typeof PlansStep>>()

        // Current step and validation flags
        const currentStep = ref(1)
        const emailVerified = ref(false)
        const companyValidated = ref(false)
        const signupValidated = ref(false)
        const planSelected = ref(false)
        const paymentValidated = ref(false)
        const paymentRequired = computed(() => onboardingStore.isPaymentRequired)

        // Dynamic steps (new order)
        const steps = computed(() => {
            const baseSteps = [
                { title: 'Email Verification', description: 'Verify your work email' },
                { title: 'Company Details', description: 'Tell us about your business' },
                { title: 'Create Account', description: 'Setup your personal credentials' },
                { title: 'Choose Plan', description: 'Select your subscription plan' },
            ]
            if (paymentRequired.value) baseSteps.push({ title: 'Payment', description: 'Complete secure provider checkout' })
            return baseSteps
        })

        const totalSteps = computed(() => steps.value.length)

        const canContinue = computed(() => {
            const step = currentStep.value
            if (step === 1) return emailVerified.value
            if (step === 2) return companyValidated.value
            if (step === 3) return signupValidated.value
            if (step === 4) return planSelected.value
            if (step === 5 && paymentRequired.value) return false
            return false
        })

        const canSkipCurrentStep = computed(() => {
            return false
        })

        const showBackButton = computed(() => {
            return currentStep.value > 1 && currentStep.value <= totalSteps.value
        })

        // Validation handlers
        const handleEmailVerified = (isValid: boolean) => {
            emailVerified.value = isValid
        }

        const handleCompanyValidated = (isValid: boolean) => {
            companyValidated.value = isValid
        }

        const handleCompanyCreated = (id: number) => {
            onboardingStore.setCompanyId(id)
        }

        const handleSignupValidated = (isValid: boolean) => {
            signupValidated.value = isValid
        }

        const handleUserCreated = (id: number) => {
            onboardingStore.setUserId(id)
        }

        const handlePlanSelected = (isValid: boolean) => {
            planSelected.value = isValid
        }

        const handlePaymentValidated = (isValid: boolean) => {
            paymentValidated.value = isValid
        }

        // Navigation
        const handleContinue = async () => {
            // Step 2: save company
            if (currentStep.value === 2 && companyValidated.value) {
                try {
                    await companyRef.value?.saveCompany()
                } catch (error) {
                    console.error('Company creation failed:', error)
                    return
                }
            }

            // Step 3: save user
            if (currentStep.value === 3 && signupValidated.value) {
                try {
                    await signupRef.value?.saveUser()
                } catch (error) {
                    console.error('User creation failed:', error)
                    return
                }
            }

            if (currentStep.value === 4 && planSelected.value && !paymentRequired.value) {
                // Tenant bootstrap is deliberately deferred to a later slice.
                return
            }

            // Move to next step if not final
            if (currentStep.value < totalSteps.value) {
                currentStep.value++
            }
        }

        const handleBack = () => {
            if (currentStep.value > 1) currentStep.value--
        }

        const handleSkip = () => undefined

        onMounted(() => {
            onboardingStore.loadProgress()
            if (onboardingStore.currentStep) {
                currentStep.value = onboardingStore.currentStep
            }
            if (onboardingStore.isEmailVerified) {
                emailVerified.value = true
            }
            if (onboardingStore.companyData) {
                companyValidated.value = true
            }
            if (onboardingStore.userData) {
                signupValidated.value = true
            }
            if (onboardingStore.planData) {
                planSelected.value = true
            }
            paymentValidated.value = onboardingStore.paymentIntent?.state === 'PAYMENT_COMPLETED'
        })

        watch(currentStep, (step) => {
            onboardingStore.setCurrentStep(step)
            onboardingStore.saveProgress()
        })

        return {
            currentStep,
            steps,
            canContinue,
            canSkipCurrentStep,
            showBackButton,
            emailVerificationRef,
            signupRef,
            companyRef,
            plansRef,
            handleEmailVerified,
            handleCompanyValidated,
            handleCompanyCreated,
            handleSignupValidated,
            handleUserCreated,
            handlePlanSelected,
            handlePaymentValidated,
            paymentRequired,
            handleContinue,
            handleBack,
            handleSkip,
        }
    },
})
</script>
