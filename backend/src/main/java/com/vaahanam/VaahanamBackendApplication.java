package com.vaahanam;

import com.vaahanam.platform.config.CarpoolProperties;
import com.vaahanam.platform.config.JwtProperties;
import com.vaahanam.platform.config.PricingProperties;
import com.vaahanam.platform.config.RapidoProperties;
import com.vaahanam.platform.config.RoutingProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

@SpringBootApplication
@EnableConfigurationProperties({
        JwtProperties.class,
        PricingProperties.class,
        CarpoolProperties.class,
        RoutingProperties.class,
        RapidoProperties.class
})
public class VaahanamBackendApplication {

	public static void main(String[] args) {
		SpringApplication.run(VaahanamBackendApplication.class, args);
	}

}
