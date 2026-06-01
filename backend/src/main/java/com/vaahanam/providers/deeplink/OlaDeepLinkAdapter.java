package com.vaahanam.providers.deeplink;

import org.springframework.stereotype.Component;

@Component
public class OlaDeepLinkAdapter extends DeepLinkAdapter {

    public OlaDeepLinkAdapter() {
        super("OLA", 40, 13, 1.0);
    }
}
