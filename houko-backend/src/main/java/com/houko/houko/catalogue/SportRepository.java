package com.houko.houko.catalogue;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

interface SportRepository extends JpaRepository<Sport, UUID> {

	List<Sport> findByActiveTrueOrderByNameAsc();

	List<Sport> findBySlugInAndActiveTrue(Collection<String> slugs);

	List<Sport> findByIdInOrderByNameAsc(Collection<UUID> ids);

}
