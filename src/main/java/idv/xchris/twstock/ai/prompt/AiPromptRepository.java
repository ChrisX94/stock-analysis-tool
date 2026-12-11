package idv.xchris.twstock.ai.prompt;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface AiPromptRepository extends JpaRepository<AiPromptTemplate, Long> {

    Optional<AiPromptTemplate> findFirstByPromptKeyAndActiveTrue(String promptKey);

    Optional<AiPromptTemplate> findByPromptKeyAndVersion(String promptKey, Integer version);

    Optional<AiPromptTemplate> findTopByPromptKeyOrderByVersionDesc(String promptKey);

    List<AiPromptTemplate> findByPromptKeyOrderByVersionDesc(String promptKey);

    @Modifying
    @Query("UPDATE AiPromptTemplate t SET t.active = false WHERE t.promptKey = :promptKey AND t.active = true")
    int deactivateAll(@Param("promptKey") String promptKey);
}
