package com.aplicacionGym.gymapp.repository;

import com.aplicacionGym.gymapp.entity.GymSpace;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface GymSpaceRepository extends JpaRepository<GymSpace, Long> {

    Optional<GymSpace> findByNameIgnoreCase(String name);
}
