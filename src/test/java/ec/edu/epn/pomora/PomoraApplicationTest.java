package ec.edu.epn.pomora;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
class PomoraApplicationTest {

    @Autowired
    private EntityManager entityManager;

    @Test
    void opensDatabaseConnectionThroughJpa() {
        Object result = entityManager.createNativeQuery("SELECT 1").getSingleResult();

        assertThat(((Number) result).intValue()).isEqualTo(1);
    }
}
