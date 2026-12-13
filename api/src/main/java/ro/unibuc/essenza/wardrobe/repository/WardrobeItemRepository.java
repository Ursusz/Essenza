package ro.unibuc.essenza.wardrobe.repository;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import ro.unibuc.essenza.wardrobe.domain.WardrobeItem;

public interface WardrobeItemRepository extends JpaRepository<WardrobeItem, WardrobeItem.Key> {

    List<WardrobeItem> findByUserIdOrderByAddedAtDesc(Long userId);
}
