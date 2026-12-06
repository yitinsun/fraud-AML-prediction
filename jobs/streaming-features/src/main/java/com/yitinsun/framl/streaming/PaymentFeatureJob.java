package com.yitinsun.framl.streaming;

import org.apache.flink.streaming.api.environment.StreamExecutionEnvironment;

public final class PaymentFeatureJob {
    private PaymentFeatureJob() {
    }

    public static void main(String[] args) throws Exception {
        StreamExecutionEnvironment env = StreamExecutionEnvironment.getExecutionEnvironment();
        env.setParallelism(1);
        env.enableCheckpointing(5000);
        env.getCheckpointConfig().setCheckpointStorage("file:///tmp/framl-flink-checkpoints");
        env.execute("streaming-features");
    }
}
