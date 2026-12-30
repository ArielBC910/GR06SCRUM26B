package ec.edu.epn.pomora.configuracion;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ConfiguracionReloj {

    /** Reloj de la aplicación, siempre en UTC. Las pruebas lo sustituyen por uno controlable. */
    @Bean
    public Clock reloj() {
        return Clock.systemUTC();
    }
}
