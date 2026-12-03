package ni.edu.uam.iotaulas;

import com.jayway.jsonpath.JsonPath;
import ni.edu.uam.iotaulas.repository.BuildingRepository;
import ni.edu.uam.iotaulas.repository.ClassroomRepository;
import ni.edu.uam.iotaulas.repository.DeviceRepository;
import ni.edu.uam.iotaulas.repository.ReadingRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(PostgresTestConfiguration.class)
class ApiIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ReadingRepository readings;
    @Autowired
    private DeviceRepository devices;
    @Autowired
    private ClassroomRepository classrooms;
    @Autowired
    private BuildingRepository buildings;

    // The PostgreSQL container is shared by every test in the JVM, so start each test empty.
    @BeforeEach
    void cleanDatabase() {
        readings.deleteAll();
        devices.deleteAll();
        classrooms.deleteAll();
        buildings.deleteAll();
    }

    @Test
    void validBuilding_returns201() throws Exception {
        mockMvc.perform(post("/api/buildings").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": \"Building A\", \"address\": \"Main Campus\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").exists())
                .andExpect(jsonPath("$.name").value("Building A"));
    }

    @Test
    void invalidBuilding_returns400WithFieldErrors() throws Exception {
        mockMvc.perform(post("/api/buildings").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": \"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.name").exists())
                .andExpect(jsonPath("$.errors.address").exists());
    }

    @Test
    void invalidClassroom_returns400WithFieldErrors() throws Exception {
        mockMvc.perform(post("/api/classrooms").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\": \"A-101\", \"floor\": -1, \"capacity\": 0}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.buildingId").exists())
                .andExpect(jsonPath("$.errors.floor").exists())
                .andExpect(jsonPath("$.errors.capacity").exists());
    }

    @Test
    void malformedJson_returns400() throws Exception {
        mockMvc.perform(post("/api/buildings").contentType(MediaType.APPLICATION_JSON).content("{not json"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void pageZeroAndPageOne_returnDifferentConsistentSubsets() throws Exception {
        for (int i = 1; i <= 5; i++) {
            createBuilding("Building " + i);
        }

        mockMvc.perform(get("/api/buildings?page=0&size=2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)))
                .andExpect(jsonPath("$.content[0].name").value("Building 1"))
                .andExpect(jsonPath("$.content[1].name").value("Building 2"))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(2))
                .andExpect(jsonPath("$.totalElements").value(5))
                .andExpect(jsonPath("$.totalPages").value(3))
                .andExpect(jsonPath("$.first").value(true))
                .andExpect(jsonPath("$.last").value(false));

        mockMvc.perform(get("/api/buildings?page=1&size=2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)))
                .andExpect(jsonPath("$.content[0].name").value("Building 3"))
                .andExpect(jsonPath("$.content[0].name", not(is("Building 1"))))
                .andExpect(jsonPath("$.page").value(1))
                .andExpect(jsonPath("$.first").value(false))
                .andExpect(jsonPath("$.last").value(false));
    }

    @Test
    void differentSize_changesContentLength() throws Exception {
        for (int i = 1; i <= 5; i++) {
            createBuilding("Building " + i);
        }

        mockMvc.perform(get("/api/buildings?page=0&size=3"))
                .andExpect(jsonPath("$.content", hasSize(3)));
        mockMvc.perform(get("/api/buildings?page=0&size=5"))
                .andExpect(jsonPath("$.content", hasSize(5)))
                .andExpect(jsonPath("$.last").value(true));
    }

    @Test
    void defaultPagination_usesPageZeroAndSizeTen() throws Exception {
        mockMvc.perform(get("/api/buildings"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(10));
    }

    @Test
    void oversizedPage_isClampedAndInvalidSizeReturns400() throws Exception {
        mockMvc.perform(get("/api/buildings?size=500"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.size").value(50));
        mockMvc.perform(get("/api/buildings?size=0"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void negativePage_returns400() throws Exception {
        mockMvc.perform(get("/api/buildings?page=-1"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void invalidDevice_returns400WithFieldErrors() throws Exception {
        mockMvc.perform(post("/api/devices").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": \"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.classroomId").exists())
                .andExpect(jsonPath("$.errors.name").exists());
    }

    @Test
    void deviceWithUnknownClassroom_returns404() throws Exception {
        mockMvc.perform(post("/api/devices").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"classroomId\": 999, \"type\": \"TEMPERATURE\", \"name\": \"Sensor 1\"}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void unknownId_returns404()throws Exception {
        mockMvc.perform(get("/api/buildings/999")).andExpect(status().isNotFound());
        mockMvc.perform(get("/api/classrooms/999")).andExpect(status().isNotFound());
        mockMvc.perform(get("/api/devices/999")).andExpect(status().isNotFound());
        mockMvc.perform(get("/api/devices/999/readings")).andExpect(status().isNotFound());
    }

    @Test
    void classroomWithUnknownBuilding_returns404() throws Exception {
        mockMvc.perform(post("/api/classrooms").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"buildingId\": 999, \"code\": \"A-101\", \"floor\": 1, \"capacity\": 30}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void readings_areListedNewestFirstAndPaginated() throws Exception {
        long buildingId = createBuilding("Building 1");
        long classroomId = idOf(post("/api/classrooms"),
                "{\"buildingId\": " + buildingId + ", \"code\": \"A-101\", \"floor\": 1, \"capacity\": 30}");
        long deviceId = idOf(post("/api/devices"),
                "{\"classroomId\": " + classroomId + ", \"type\": \"TEMPERATURE\", \"name\": \"Sensor 1\"}");

        for (int minute = 1; minute <= 3; minute++) {
            mockMvc.perform(post("/api/devices/" + deviceId + "/readings")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"metric\": \"temperature\", \"value\": " + (20 + minute)
                                    + ", \"unit\": \"C\", \"recordedAt\": \"2026-01-01T10:0" + minute + ":00Z\"}"))
                    .andExpect(status().isCreated());
        }

        mockMvc.perform(get("/api/devices/" + deviceId + "/readings?page=0&size=2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)))
                .andExpect(jsonPath("$.content[0].value").value(23.0))
                .andExpect(jsonPath("$.content[1].value").value(22.0))
                .andExpect(jsonPath("$.totalElements").value(3));
        mockMvc.perform(get("/api/devices/" + deviceId + "/readings?page=1&size=2"))
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].value").value(21.0));
    }

    private long createBuilding(String name) throws Exception {
        return idOf(post("/api/buildings"), "{\"name\": \"" + name + "\", \"address\": \"Main Campus\"}");
    }

    private long idOf(org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder request,
                      String json) throws Exception {
        MvcResult result = mockMvc.perform(request.contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isCreated())
                .andReturn();
        String body = result.getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }
}
