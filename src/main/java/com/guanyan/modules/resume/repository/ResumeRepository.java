package com.guanyan.modules.resume.repository;

import com.guanyan.modules.resume.model.ResumeEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ResumeRepository extends JpaRepository<ResumeEntity,Long> {
}
