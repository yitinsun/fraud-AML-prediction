export const typologies = [
  { typology: "APP scam with live coaching", signal: "active_call_new_payee", action: "bindings section 8" },
  { typology: "Mule pass-through", signal: "in_to_out_ratio_1h >= 0.90", action: "bindings section 8" },
  { typology: "Fan-in collection account", signal: "bene_fan_in_unique_24h >= 8", action: "bindings section 8" },
  { typology: "Shared-device ring", signal: "device_shared_cust_7d >= 3", action: "bindings section 8" },
  { typology: "New-device high amount", signal: "new_device_and_high_amt", action: "bindings section 8" },
  { typology: "Early bust-out", signal: "account_age_days < 30 and amount_zscore_90d >= 3", action: "bindings section 8" },
  { typology: "Sanctions, corridor, or freeze", signal: "rules in bindings section 6", action: "BLOCK" },
  { typology: "Synthetic onboarding", signal: "POST /v1/onboarding/assess", action: "bindings section 10" }
];
