package ni.edu.uam.iotaulas;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(PostgresTestConfiguration.class)
class MetricTypeApiTest {

    @Autowired private MockMvc mockMvc;

    @Test
    void list_returnsTheSeededCatalogSortedByCode() throws Exception {
        mockMvc.perform(get("/api/metric-types"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(5)))
                .andExpect(jsonPath("$[0].code").value("humidity"))
                .andExpect(jsonPath("$[0].displayName").value("Humedad"))
                .andExpect(jsonPath("$[0].minValid").value(0.0))
                .andExpect(jsonPath("$[0].maxValid").value(100.0))
                .andExpect(jsonPath("$[4].code").value("temperature"));
    }
}
