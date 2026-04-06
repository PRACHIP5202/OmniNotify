package com.example.omni.repository;

import com.example.omni.model.DeliveryLog;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface DeliveryLogRepository extends JpaRepository<DeliveryLog, UUID> {
	List<DeliveryLog> findAllByChannelIgnoreCase(String channel);
	void deleteByChannelIgnoreCase(String channel);
}