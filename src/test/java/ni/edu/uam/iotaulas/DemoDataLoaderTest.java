package ni.edu.uam.iotaulas;

import ni.edu.uam.iotaulas.demo.DemoDataLoader;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;

/** The "demo" profile loads a coherent sample campus through the real services, and only once. */
@SpringBootTest
@ActiveProfiles({"dev", "demo"})
@Import(PostgresTestConfiguration.class)
class DemoDataLoaderTest {

    @Autowired private DemoDataLoader loader;
    @Autowired private JdbcTemplate jdbc;

    private int count(String table) {
        return jdbc.queryForObject("SELECT count(*) FROM " + table, Integer.class);
    }

    @Test
    void demoProfile_loadsACoherentCampus_andIsIdempotent() {
        assertThat(count("building")).isEqualTo(2);
        assertThat(count("classroom")).isEqualTo(5);
        assertThat(count("app_user")).isEqualTo(6);
        assertThat(count("device")).isEqualTo(5 * 5 + 2);
        assertThat(count("schedule")).isEqualTo(4);
        assertThat(count("maintenance_request")).isEqualTo(2);
        assertThat(count("command")).isEqualTo(2);
        assertThat(count("reading")).isEqualTo(20 * 13);
        assertThat(count("reading_latest")).isEqualTo(20);

        // The planted hot reading opened exactly one alert; the rest stay below the thresholds.
        assertThat(count("alert")).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT observed_value FROM alert", Double.class)).isEqualTo(31.2);

        loader.load();
        assertThat(count("building")).isEqualTo(2);
        assertThat(count("app_user")).isEqualTo(6);
    }

    @Test
    void demoUsers_haveHashedPasswords() {
        assertThat(jdbc.queryForList("SELECT password_hash FROM app_user", String.class))
                .allSatisfy(hash -> assertThat(hash).startsWith("$2").doesNotContain("demo12345"));
    }
}
