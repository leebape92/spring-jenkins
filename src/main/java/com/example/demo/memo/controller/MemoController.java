package com.example.demo.memo.controller;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import com.example.demo.memo.entity.MemoEntity;
import com.example.demo.memo.repository.MemoRepository;

@RestController
public class MemoController {

    private final MemoRepository memoRepository;

    public MemoController(MemoRepository memoRepository) {
        this.memoRepository = memoRepository;
    }

    public record MemoRequest(String content) {
    }

    @PostMapping("/saveMemo")
    public MemoEntity saveMemo(@RequestBody MemoRequest request) {
        return memoRepository.save(new MemoEntity(request.content()));
    }

    @GetMapping("/findAllMemo")
    public List<MemoEntity> findAllMemo() {
        return memoRepository.findAll();
    }
}