import { defineStore } from "pinia";
import { ref, computed } from "vue";
import type {
  UserData,
  CompanyData,
  PlanData,
  WarehouseData,
  ConfigData,
  PaymentInfo,
} from "@/types/onboarding";

interface EmailVerificationData {
  email: string;
  verified: boolean;
  verificationCode?: string;
}

export interface PosSettingsData {
  warehouseId: number;
  defaultCurrencyId: number;
  defaultPaymentMethod?: string;
  defaultCustomerId?: number;
}

export const useOnboardingStore = defineStore("onboarding", () => {
  // State
  const currentStep = ref(1);
  const userId = ref<number | null>(null);
  const companyId = ref<number | null>(null);
  const onboardingToken = ref<string | null>(null);
  const sessionId = ref<string | null>(null);
  const onboardingVersion = ref<number | null>(null);
  const nextRequiredAction = ref<string | null>(null);
  const planIntentSignature = ref<string | null>(null);
  const planIdempotencyKey = ref<string | null>(null);
  const paymentIntent = ref<import("@/types/onboarding").OnboardingPaymentIntent | null>(null);
  const paymentIdempotencyKey = ref<string | null>(null);
  const userData = ref<UserData | null>(null);
  const companyData = ref<CompanyData | null>(null);
  const planData = ref<PlanData | null>(null);
  const paymentInfo = ref<PaymentInfo | null>(null);
  const warehouseData = ref<WarehouseData | null>(null);
  const configData = ref<ConfigData | null>(null);
  const posSettingsData = ref<PosSettingsData | null>(null);
  const completedSteps = ref<number[]>([]);
  const emailData = ref<EmailVerificationData>({
    email: "",
    verified: false,
  });

  // Getters
  const getEmail = computed(() => emailData.value.email);
  const isEmailVerified = computed(() => emailData.value.verified);
  const isPaymentRequired = computed(() => {
    return planData.value?.paymentRequired ?? false;
  });

  const posStepNumber = computed(() => (isPaymentRequired.value ? 7 : 6));
  const warehouseStepNumber = computed(() => (isPaymentRequired.value ? 6 : 5));

  // Actions
  const setUserId = (id: number) => (userId.value = id);
  const setCompanyId = (id: number) => (companyId.value = id);
  const setOnboardingToken = (token: string) => (onboardingToken.value = token);
  const setOnboardingSession = (id: string, version?: number) => {
    sessionId.value = id;
    if (version !== undefined) onboardingVersion.value = version;
  };

  const setUserData = (data: UserData) => {
    userData.value = data;
    markStepComplete(3);
  };

  const setCompanyData = (data: CompanyData) => {
    companyData.value = data;
    markStepComplete(2);
  };

  const setPlanData = (data: PlanData) => {
    planData.value = data;
    if (!data.paymentRequired) paymentInfo.value = null;
    markStepComplete(4);
  };

  const applyAuthoritativeStatus = (status: import("@/types/onboarding").OnboardingStatus) => {
    sessionId.value = status.sessionId;
    onboardingVersion.value = status.version;
    nextRequiredAction.value = status.nextRequiredAction || null;
    planData.value = status.entitlementIntent || null;
    paymentIntent.value = status.paymentIntent || null;
    if (status.entitlementIntent) markStepComplete(4);
  };

  const idempotencyKeyFor = (signature: string) => {
    if (planIntentSignature.value !== signature || !planIdempotencyKey.value) {
      planIntentSignature.value = signature;
      const bytes = crypto.getRandomValues(new Uint8Array(16));
      planIdempotencyKey.value = Array.from(bytes, byte => byte.toString(16).padStart(2, "0")).join("");
    }
    return planIdempotencyKey.value as string;
  };

  const paymentKeyForCurrentIntent = () => {
    if (!paymentIdempotencyKey.value) {
      const bytes = crypto.getRandomValues(new Uint8Array(16));
      paymentIdempotencyKey.value = Array.from(bytes, byte => byte.toString(16).padStart(2, "0")).join("");
    }
    return paymentIdempotencyKey.value;
  };

  const setPaymentInfo = (data: PaymentInfo) => {
    paymentInfo.value = data;
    if (isPaymentRequired.value) markStepComplete(5);
  };

  const setWarehouseData = (data: WarehouseData) => {
    warehouseData.value = data;
    markStepComplete(warehouseStepNumber.value);
  };

  const setPosSettingsData = (data: PosSettingsData) => {
    posSettingsData.value = data;
    markStepComplete(posStepNumber.value);
  };

  const setConfigData = (data: ConfigData) => {
    configData.value = data;
    // Not used in new flow; keep but don't mark step
  };

  const setCurrentStep = (step: number) => {
    currentStep.value = step;
  };

  const markStepComplete = (step: number) => {
    if (!completedSteps.value.includes(step)) {
      completedSteps.value.push(step);
    }
  };

  const setDefaultWarehouse = () => {
    warehouseData.value = {
      name: "Main Warehouse",
      code: "WH-001",
      type: "retail",
      address: companyData.value?.address || {
        street: "",
        city: "",
        state: "",
        postalCode: "",
        country: "",
      },
      managerName: userData.value?.name || "",
      managerEmail: userData.value?.email || "",
      phone: companyData.value?.phone || "",
      currency: companyData.value?.primaryCurrency || "USD",
      isDefault: true,
      settings: {
        enableInventoryTracking: true,
        enableBarcode: true,
        lowStockAlert: 10,
        requireApproval: false,
        enablePos: true,
        enableReceiving: true,
      },
    };
    markStepComplete(warehouseStepNumber.value);
  };

  const setDefaultConfiguration = () => {
    configData.value = {
      posSettings: {
        receiptHeader: "",
        receiptFooter: "Thank you for your business!",
        defaultTaxRate: 0,
        roundOffAmount: false,
        enableCustomerDisplay: true,
        enableCashDrawer: true,
        printReceipt: true,
        emailReceipt: false,
      },
      inventorySettings: {
        enableBatchTracking: false,
        enableExpiryTracking: false,
        defaultReorderPoint: 10,
        autoUpdateStock: true,
      },
      salesSettings: {
        defaultPaymentMethod: "cash",
        defaultCustomer: "walkin",
        enableDiscount: true,
        enableServiceCharges: false,
      },
      purchaseSettings: {
        defaultSupplier: "primary",
        enablePurchaseOrder: true,
        autoCreateGRN: false,
      },
      notificationSettings: {
        emailNotifications: true,
        pushNotifications: true,
        lowStockAlerts: true,
        dailyReports: true,
        weeklyReports: false,
      },
    };
    // Not marking step because configuration step is removed
  };

  const saveProgress = async () => {
    const data = {
      currentStep: currentStep.value,
      userId: userId.value,
      companyId: companyId.value,
      onboardingToken: onboardingToken.value,
      sessionId: sessionId.value,
      onboardingVersion: onboardingVersion.value,
      nextRequiredAction: nextRequiredAction.value,
      userData: userData.value,
      companyData: companyData.value,
      planData: planData.value,
      paymentIntent: paymentIntent.value,
      paymentIdempotencyKey: paymentIdempotencyKey.value,
      paymentInfo: paymentInfo.value,
      warehouseData: warehouseData.value,
      configData: configData.value,
      posSettingsData: posSettingsData.value,
      completedSteps: completedSteps.value,
      emailData: emailData.value,
    };
    localStorage.setItem("onboarding", JSON.stringify(data));
  };

  const loadProgress = () => {
    const saved = localStorage.getItem("onboarding");
    if (saved) {
      const data = JSON.parse(saved);
      currentStep.value = data.currentStep || 1;
      userId.value = data.userId || null;
      companyId.value = data.companyId || null;
      onboardingToken.value = data.onboardingToken || null;
      sessionId.value = data.sessionId || null;
      onboardingVersion.value = data.onboardingVersion ?? null;
      nextRequiredAction.value = data.nextRequiredAction || null;
      userData.value = data.userData || null;
      companyData.value = data.companyData || null;
      planData.value = data.planData || null;
      paymentIntent.value = data.paymentIntent || null;
      paymentIdempotencyKey.value = data.paymentIdempotencyKey || null;
      paymentInfo.value = data.paymentInfo || null;
      warehouseData.value = data.warehouseData || null;
      configData.value = data.configData || null;
      posSettingsData.value = data.posSettingsData || null;
      completedSteps.value = data.completedSteps || [];
      emailData.value = data.emailData || { email: "", verified: false };
    }
  };

  const clearProgress = () => {
    localStorage.removeItem("onboarding");
    // reset all refs
    currentStep.value = 1;
    userId.value = null;
    companyId.value = null;
    onboardingToken.value = null;
    sessionId.value = null;
    onboardingVersion.value = null;
    nextRequiredAction.value = null;
    planIntentSignature.value = null;
    planIdempotencyKey.value = null;
    userData.value = null;
    companyData.value = null;
    planData.value = null;
    paymentIntent.value = null;
    paymentIdempotencyKey.value = null;
    paymentInfo.value = null;
    warehouseData.value = null;
    configData.value = null;
    posSettingsData.value = null;
    completedSteps.value = [];
    emailData.value = { email: "", verified: false };
  };

  const completeOnboarding = async () => {
    clearProgress();
  };

  // Email methods
  const setEmail = (email: string) => {
    emailData.value.email = email;
    emailData.value.verified = false;
  };

  const markEmailVerified = () => {
    emailData.value.verified = true;
    markStepComplete(1);
  };

  const setVerificationCode = (code: string) => {
    emailData.value.verificationCode = code;
  };

  return {
    // State
    currentStep,
    userId,
    companyId,
    onboardingToken,
    sessionId,
    onboardingVersion,
    nextRequiredAction,
    userData,
    companyData,
    planData,
    paymentIntent,
    paymentInfo,
    warehouseData,
    configData,
    posSettingsData,
    completedSteps,
    emailData,

    // Getters
    getEmail,
    isEmailVerified,
    isPaymentRequired,
    posStepNumber,
    warehouseStepNumber,

    // Actions
    setUserId,
    setCompanyId,
    setOnboardingToken,
    setOnboardingSession,
    setUserData,
    setCompanyData,
    setPlanData,
    applyAuthoritativeStatus,
    idempotencyKeyFor,
    paymentKeyForCurrentIntent,
    setPaymentInfo,
    setWarehouseData,
    setPosSettingsData,
    setConfigData,
    setCurrentStep,
    markStepComplete,
    setDefaultWarehouse,
    setDefaultConfiguration,
    saveProgress,
    loadProgress,
    clearProgress,
    completeOnboarding,
    setEmail,
    markEmailVerified,
    setVerificationCode,
  };
});
