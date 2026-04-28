package com.forge.bridge;

parcelable StreamResponseParcel {
    String type;
    String chunk;
    String provider;
    String model;
    String finishReason;
    int inputTokens;
    int outputTokens;
}
