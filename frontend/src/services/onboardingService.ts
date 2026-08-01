import api from "./api";
import type { OnboardingStatus, OnboardingPaymentIntent } from "@/types/onboarding";
import type { BillingCycle } from "@/enums/BillingCycle";

export interface SelectOnboardingPlanRequest {
  planId: number;
  billingCycle: BillingCycle;
  trialRequested: boolean;
  expectedVersion: number;
}

export const getCurrentOnboarding = () =>
  api.get<OnboardingStatus>("/onboarding/current");

export const getOnboardingStatus = (sessionId: string) =>
  api.get<OnboardingStatus>(`/onboarding/sessions/${sessionId}`);

export const selectOnboardingPlan = (
  sessionId: string,
  idempotencyKey: string,
  request: SelectOnboardingPlanRequest,
) => api.post<OnboardingStatus>(`/onboarding/sessions/${sessionId}/plan`, request, {
  headers: { "Idempotency-Key": idempotencyKey },
});

export const initiateOnboardingPayment = (
  sessionId: string,
  idempotencyKey: string,
  expectedVersion: number,
) => api.post<OnboardingPaymentIntent>(`/onboarding/sessions/${sessionId}/payment`,
  { expectedVersion }, { headers: { "Idempotency-Key": idempotencyKey } });
