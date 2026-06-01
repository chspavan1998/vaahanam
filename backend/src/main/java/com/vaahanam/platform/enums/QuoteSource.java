package com.vaahanam.platform.enums;

public enum QuoteSource {
    /** OSRM + heuristic until client session quotes Rapido */
    PLANNING_ESTIMATE,
    /** Live fare from Rapido WebView in active session */
    CLIENT_RAPIDO_SESSION,
    /** Hyderabad metro static / adapter */
    METRO
}
