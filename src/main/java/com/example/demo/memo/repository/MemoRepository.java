package com.example.demo.memo.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.example.demo.memo.entity.MemoEntity;

public interface MemoRepository extends JpaRepository<MemoEntity, Long> {
}