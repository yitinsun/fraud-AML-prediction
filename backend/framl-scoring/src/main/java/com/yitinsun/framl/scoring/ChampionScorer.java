package com.yitinsun.framl.scoring;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public final class ChampionScorer {

    public static final String CHAMPION = "framl-ensemble-v4.2.1";
    public static final String SHADOW = "framl-transformer-v5.0.0-rc2";

    private ChampionScorer() {
    }

    public record Features(
            int outTxCount1h,
            double outAmountSum24h,
            double inToOutRatio1h,
            long timeSinceLastInSec,
            double amountZscore90d,
            boolean isFirstTimeBeneficiary,
            boolean newDeviceAndHighAmt,
            boolean activeCallNewPayee,
            boolean ipProxyOrHostingFlag,
            int deviceSharedCust7d,
            int beneFanInUnique24h,
            int minHopsToSarEntity,
            double gnnMuleEmbeddingScore,
            int accountAgeDays,
            double sanctionsPepMaxScore) {
    }

    public record Reason(String code, String feature, double value, double shapContribution, String description) {
    }

    public record Result(double composite, double fraud, double aml, List<Reason> topReasons, boolean newDevice,
                         boolean heavy) {
    }

    public static Result score(Features features) {
        List<Reason> fired = new ArrayList<>();
        consider(fired, features.activeCallNewPayee(), "RC_ACTIVE_CALL_NEW_PAYEE", "active_call_new_payee",
                features.activeCallNewPayee() ? 1 : 0, 0.31);
        consider(fired, features.inToOutRatio1h() >= 0.90, "RC_RAPID_PASS_THROUGH", "in_to_out_ratio_1h",
                features.inToOutRatio1h(), 0.24);
        consider(fired, features.gnnMuleEmbeddingScore() >= 0.80, "RC_GRAPH_MULE_TOPOLOGY", "gnn_mule_embedding_score",
                features.gnnMuleEmbeddingScore(), 0.19);
        consider(fired, features.isFirstTimeBeneficiary(), "RC_FIRST_TIME_BENEFICIARY", "is_first_time_beneficiary",
                features.isFirstTimeBeneficiary() ? 1 : 0, 0.08);
        consider(fired, features.beneFanInUnique24h() >= 8, "RC_BENE_FAN_IN", "bene_fan_in_unique_24h",
                features.beneFanInUnique24h(), 0.07);
        consider(fired, features.accountAgeDays() < 30, "RC_NEW_ACCOUNT", "account_age_days",
                features.accountAgeDays(), 0.06);
        consider(fired, features.amountZscore90d() >= 3, "RC_AMOUNT_ZSCORE", "amount_zscore_90d",
                features.amountZscore90d(), 0.05);
        consider(fired, features.minHopsToSarEntity() >= 0 && features.minHopsToSarEntity() <= 2,
                "RC_SAR_PROXIMITY", "min_hops_to_sar_entity", features.minHopsToSarEntity(), 0.05);
        consider(fired, features.deviceSharedCust7d() >= 3, "RC_SHARED_DEVICE", "device_shared_cust_7d",
                features.deviceSharedCust7d(), 0.04);
        double sum = fired.stream().mapToDouble(Reason::shapContribution).sum();
        double fraud = fired.stream().filter(ChampionScorer::isFraud).mapToDouble(Reason::shapContribution).sum();
        double aml = fired.stream().filter(reason -> !isFraud(reason)).mapToDouble(Reason::shapContribution).sum();
        boolean heavy = fired.stream().anyMatch(reason -> reason.code().equals("RC_ACTIVE_CALL_NEW_PAYEE")
                || reason.code().equals("RC_RAPID_PASS_THROUGH")
                || reason.code().equals("RC_GRAPH_MULE_TOPOLOGY"));
        List<Reason> top = fired.stream()
                .sorted(Comparator.comparingDouble(Reason::shapContribution).reversed()
                        .thenComparing(Reason::code))
                .limit(3)
                .toList();
        return new Result(Math.min(1.0, sum), Math.min(1.0, fraud), Math.min(1.0, aml), top,
                features.newDeviceAndHighAmt(), heavy);
    }

    public static String action(Result result) {
        if (result.composite() >= 0.85 && result.heavy()) {
            return "HOLD_AND_CHALLENGE";
        }
        if (result.composite() >= 0.65 || result.newDevice()) {
            return "STEP_UP_AUTH";
        }
        return "ALLOW";
    }

    public static String disposition(String action) {
        return switch (action) {
            case "HOLD_AND_CHALLENGE" -> "FRAML_APP_MULE_HIGH_RISK";
            case "STEP_UP_AUTH" -> "FRAML_STEP_UP";
            default -> "FRAML_ALLOW";
        };
    }

    public static String challenge(String action) {
        return switch (action) {
            case "HOLD_AND_CHALLENGE" -> "COOLING_OFF_WARNING_AND_OUT_OF_BAND_CALLBACK";
            case "STEP_UP_AUTH" -> "STEP_UP_AUTH";
            default -> "NONE";
        };
    }

    public static String queue(String action) {
        return switch (action) {
            case "HOLD_AND_CHALLENGE" -> "PRIORITY_FRAML_INVESTIGATIONS";
            case "STEP_UP_AUTH" -> "FRAUD_STEP_UP";
            case "BLOCK" -> "SANCTIONS_REVIEW";
            default -> "NONE";
        };
    }

    private static boolean isFraud(Reason reason) {
        return reason.code().equals("RC_ACTIVE_CALL_NEW_PAYEE")
                || reason.code().equals("RC_FIRST_TIME_BENEFICIARY")
                || reason.code().equals("RC_NEW_ACCOUNT")
                || reason.code().equals("RC_AMOUNT_ZSCORE");
    }

    private static void consider(List<Reason> fired, boolean condition, String code, String feature, double value,
                                 double weight) {
        if (condition) {
            fired.add(new Reason(code, feature, value, weight, code));
        }
    }
}
