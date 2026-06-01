package com.vaahanam.providers.rapido;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RapidoCurlParserTest {

    @Test
    void parsesAuthorizationAndSessionHeaders() {
        String curl = """
                curl 'https://m.rapido.bike/pwa/api/pricing/getFareEstimate' \\
                  -H 'authorization: Bearer eyJhbGciOiJIUzI1NiJ9.eyJfaWQiOiI1YzBlNjdlOTk4NjVjMjcyMDQ1NmVkNTMiLCJ1c2VySWQiOiI1YzBlNjdlOTk4NjVjMjcyMDQ1NmVkNTMifQ.sig' \\
                  -H 'x-m: header-m' \\
                  -H 'x-pm: header-pm' \\
                  -H 'x-km: header-km' \\
                  -H 'x-ekref: header-ek' \\
                  -H 'x-consumer-username: 5c0e67e99865c2720456ed53:'
                """;

        RapidoCurlParser.ParsedSession parsed = RapidoCurlParser.parse(curl);

        assertEquals("5c0e67e99865c2720456ed53", parsed.rapidoUserId());
        assertTrue(parsed.accessToken().startsWith("eyJ"));
        assertEquals("header-m", parsed.sessionHeaders().get("x-m"));
        assertEquals("header-pm", parsed.sessionHeaders().get("x-pm"));
        assertEquals("header-km", parsed.sessionHeaders().get("x-km"));
        assertEquals("header-ek", parsed.sessionHeaders().get("x-ekref"));
    }
}
