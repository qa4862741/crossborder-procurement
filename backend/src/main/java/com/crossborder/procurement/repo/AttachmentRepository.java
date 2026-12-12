package com.crossborder.procurement.repo;

import com.crossborder.procurement.domain.Attachment;
import com.crossborder.procurement.domain.enums.AttachmentOwnerType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface AttachmentRepository extends JpaRepository<Attachment, Long> {

    List<Attachment> findByOwnerTypeAndOwnerIdOrderByIdAsc(AttachmentOwnerType ownerType, Long ownerId);

    List<Attachment> findByIdInAndUploadedBy(Collection<Long> ids, Long uploadedBy);

    Optional<Attachment> findByStoredName(String storedName);
}
