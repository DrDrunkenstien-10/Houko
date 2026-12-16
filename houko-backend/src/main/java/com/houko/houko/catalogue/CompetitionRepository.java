package com.houko.houko.catalogue;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

interface CompetitionRepository extends JpaRepository<Competition, UUID> {

	List<Competition> findBySportIdInAndActiveTrue(Collection<UUID> sportIds);

	List<Competition> findByIdInAndActiveTrue(Collection<UUID> ids);

}
