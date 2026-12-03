package ni.edu.uam.iotaulas;

import ni.edu.uam.iotaulas.model.AppUser;
import ni.edu.uam.iotaulas.model.Building;
import ni.edu.uam.iotaulas.model.Classroom;
import ni.edu.uam.iotaulas.model.Role;
import ni.edu.uam.iotaulas.repository.AppUserRepository;
import ni.edu.uam.iotaulas.repository.BuildingRepository;
import ni.edu.uam.iotaulas.repository.ClassroomRepository;
import ni.edu.uam.iotaulas.repository.MetricTypeRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Verifies that the rules added by V2 are enforced by PostgreSQL itself, bypassing the service layer.
 */
@SpringBootTest
@Import(PostgresTestConfiguration.class)
class DatabaseIntegrityTest {

    @Autowired
    private AppUserRepository users;
    @Autowired
    private BuildingRepository buildings;
    @Autowired
    private ClassroomRepository classrooms;
    @Autowired
    private MetricTypeRepository metricTypes;

    // metric_type is seeded by Flyway and is intentionally never deleted.
    @AfterEach
    void cleanDatabase() {
        classrooms.deleteAll();
        buildings.deleteAll();
        users.deleteAll();
    }

    @Test
    void emailUniqueness_isCaseInsensitive() {
        users.saveAndFlush(new AppUser("Ana", "ana@uam.edu.ni", "hash", Role.TEACHER));

        assertThatThrownBy(() -> users.saveAndFlush(new AppUser("Ana 2", "ANA@uam.edu.ni", "hash", Role.TEACHER)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void classroomCapacityZero_isRejectedByCheckConstraint() {
        Building building = buildings.saveAndFlush(new Building("Building A", "Main Campus"));

        assertThatThrownBy(() -> classrooms.saveAndFlush(new Classroom(building, "A-101", 1, 0)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void newColumns_getDefaults() {
        AppUser user = users.saveAndFlush(new AppUser("Ana", "ana@uam.edu.ni", "hash", Role.ADMIN));
        Building building = buildings.saveAndFlush(new Building("Building A", "Main Campus"));
        Classroom classroom = classrooms.saveAndFlush(new Classroom(building, "A-101", 0, 30));

        assertThat(user.isActive()).isTrue();
        assertThat(user.getCreatedAt()).isNotNull();
        assertThat(building.getCreatedAt()).isNotNull();
        assertThat(classroom.isActive()).isTrue();
    }

    @Test
    void metricCatalog_isSeededByFlyway() {
        assertThat(metricTypes.findById("temperature")).isPresent();
        assertThat(metricTypes.count()).isGreaterThanOrEqualTo(5);
    }
}
