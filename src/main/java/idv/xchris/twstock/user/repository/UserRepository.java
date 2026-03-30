package idv.xchris.twstock.user.repository;

import idv.xchris.twstock.stock.model.StockMaster;
import idv.xchris.twstock.user.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<User, Integer> {
    Optional<User> findByUsername(String username);

}
