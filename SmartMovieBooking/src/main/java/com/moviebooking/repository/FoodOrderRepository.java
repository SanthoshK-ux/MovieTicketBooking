package com.moviebooking.repository;

import com.moviebooking.model.FoodOrder;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface FoodOrderRepository extends JpaRepository<FoodOrder, Long> {

    List<FoodOrder> findByUserIdOrderByOrderTimeDesc(Long userId);

    List<FoodOrder> findTop6ByOrderByOrderTimeDesc();

    List<FoodOrder> findAllByOrderByOrderTimeDesc();

    @Query("select count(i) > 0 from FoodOrderItem i where i.foodItem.id = :foodItemId")
    boolean existsOrderItemForFood(@Param("foodItemId") Long foodItemId);
}
