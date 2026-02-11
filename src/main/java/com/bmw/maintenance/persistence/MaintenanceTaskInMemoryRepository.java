package com.bmw.maintenance.persistence;

import com.bmw.maintenance.commons.serialization.VersionedSchemaSerDes;
import com.bmw.maintenance.domain.MaintenanceTask;
import com.bmw.maintenance.domain.TaskStatus;
import com.bmw.maintenance.domaininteraction.MaintenanceTasks;
import com.bmw.maintenance.persistence.mapper.MaintenanceTaskMapper;
import com.bmw.maintenance.persistence.mapper.MaintenanceTaskSchemaVLatest;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.NotFoundException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@ApplicationScoped
public class MaintenanceTaskInMemoryRepository implements MaintenanceTasks {

    @Inject
    MaintenanceTaskPanacheRepository repository;

    @Inject
    MaintenanceTaskMapper mapper;

    @Inject
    VersionedSchemaSerDes serializer;

    @Override
    @Transactional
    public MaintenanceTask create(MaintenanceTask task) {
        MaintenanceTaskSchemaVLatest.MaintenanceTask schema = mapper.toSchema(task);
        String serializedAggregate = (String) serializer.serialize(schema);

        MaintenanceTaskEntity entity = new MaintenanceTaskEntity();
        entity.setAggregate(serializedAggregate);
        entity.setCreatedAt(LocalDateTime.now());
        entity.setUpdatedAt(LocalDateTime.now());

        repository.persist(entity);

        schema.setTaskId(entity.getId());
        return mapper.toDomain(schema);
    }

    @Override
    @Transactional
    public MaintenanceTask updateStatus(String taskId, TaskStatus newStatus) {
        Long id = Long.valueOf(taskId);
        MaintenanceTaskEntity entity = repository.findById(id);
        if (entity == null) {
            throw new NotFoundException("Maintenance task not found: " + taskId);
        }

        MaintenanceTaskSchemaVLatest.MaintenanceTask schema =
                (MaintenanceTaskSchemaVLatest.MaintenanceTask) serializer.deserialize(entity.getAggregate());

        schema.setStatus(TaskStatus.valueOf(newStatus.name()));
        entity.setAggregate((String) serializer.serialize(schema));
        entity.setUpdatedAt(LocalDateTime.now());

        repository.persist(entity);
        return mapper.toDomain(schema);
    }

    @Override
    @Transactional
    public MaintenanceTask upsertNotes(String taskId, String notes) {
        Long id = Long.valueOf(taskId);
        MaintenanceTaskEntity entity = repository.findById(id);
        if (entity == null) {
            throw new NotFoundException("Maintenance task not found: " + taskId);
        }

        MaintenanceTaskSchemaVLatest.MaintenanceTask schema =
                (MaintenanceTaskSchemaVLatest.MaintenanceTask) serializer.deserialize(entity.getAggregate());

        schema.setNotes(notes);
        entity.setAggregate((String) serializer.serialize(schema));
        entity.setUpdatedAt(LocalDateTime.now());

        repository.persist(entity);
        return mapper.toDomain(schema);
    }

    @Override
    public MaintenanceTask findById(String taskId) {
        Long id = Long.valueOf(taskId);
        MaintenanceTaskEntity entity = repository.findById(id);
        if (entity == null) {
            throw new NotFoundException("Maintenance task not found: " + taskId);
        }

        MaintenanceTaskSchemaVLatest.MaintenanceTask schema =
                (MaintenanceTaskSchemaVLatest.MaintenanceTask) serializer.deserialize(entity.getAggregate());

        return mapper.toDomain(schema);
    }

    @Override
    public List<MaintenanceTask> getAllTasks() {
        return repository.listAll().stream()
                .map(e -> mapper.toDomain(
                        (MaintenanceTaskSchemaVLatest.MaintenanceTask) serializer.deserialize(e.getAggregate())
                ))
                .collect(Collectors.toList());
    }

    @Override
    public List<MaintenanceTask> findByVin(String vin) {
        return repository.listAll().stream()
                .map(e -> (MaintenanceTaskSchemaVLatest.MaintenanceTask) serializer.deserialize(e.getAggregate()))
                .filter(schema -> vin.equals(schema.getVin()))
                .map(mapper::toDomain)
                .collect(Collectors.toList());
    }
}
