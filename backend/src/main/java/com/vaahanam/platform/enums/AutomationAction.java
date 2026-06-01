package com.vaahanam.platform.enums;

public enum AutomationAction {
    /** First-time: user logs into Rapido in WebView */
    WAIT_RAPIDO_LOGIN,
    /** Inject script calls getFareEstimate for active leg */
    FETCH_RAPIDO_QUOTE,
    /** Open Rapido booking UI for active ride leg (user confirms first leg; later legs reuse session) */
    OPEN_RAPIDO_BOOKING,
    /** Metro ticket / prepare handoff */
    OPEN_METRO,
    /** No UI — leg already done */
    NONE,
    /** All legs complete */
    JOURNEY_COMPLETE
}
