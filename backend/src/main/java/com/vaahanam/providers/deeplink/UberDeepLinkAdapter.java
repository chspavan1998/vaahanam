package com.vaahanam.providers.deeplink;

import org.springframework.stereotype.Component;

@Component
public class UberDeepLinkAdapter extends DeepLinkAdapter {

    public UberDeepLinkAdapter() {
        super("UBER", 45, 14, 1.05);
    }
}
