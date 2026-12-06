package com.yitinsun.framl.batchgraph;

import org.apache.spark.sql.SparkSession;

public final class GraphBatchJob {
    private GraphBatchJob() {
    }

    public static void main(String[] args) {
        SparkSession spark = SparkSession.builder()
                .appName("batch-graph")
                .master("local[*]")
                .config("spark.ui.port", "8092")
                .getOrCreate();
        spark.stop();
    }
}
