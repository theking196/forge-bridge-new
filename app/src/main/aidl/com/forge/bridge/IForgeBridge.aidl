package com.forge.bridge;

import com.forge.bridge.MessageParcel;
import com.forge.bridge.ProviderInfoParcel;
import com.forge.bridge.StreamResponseParcel;

interface IForgeBridge {
    List<ProviderInfoParcel> getProviders();
    StreamResponseParcel generate(String providerId, String model, in List<MessageParcel> messages);
    void connectProvider(String providerId);
    void disconnectProvider(String providerId);
    String getServerStatus();
}
