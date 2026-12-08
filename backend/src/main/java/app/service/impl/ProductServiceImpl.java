
package app.service.impl;

import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Service;

import app.dao.ProductDAO;
import app.entity.Product;
import app.service.ProductService;
import app.service.StoreUserSyncService;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class ProductServiceImpl implements ProductService {

    private final ProductDAO productDAO;
    private final StoreUserSyncService storeUserSyncService;

    @Override
    public int saveProduct(Product product) {
        int result = productDAO.save(product);
        if (result > 0) {
            storeUserSyncService.syncProduct(product);
        }
        return result;
    }

    @Override
    public List<Product> getAllProducts() {
        return productDAO.findAll();
    }

    @Override
    public Optional<Product> getProductById(String productId) {
        return productDAO.findByProductId(productId);
    }

    @Override
    public List<Product> getProductsByVendorId(String vendorId) {
        return productDAO.findByVendorId(vendorId);
    }

    @Override
    public int updateProduct(Product product) {
        int result = productDAO.update(product);
        if (result > 0) {
            storeUserSyncService.syncProduct(product);
        }
        return result;
    }

    @Override
    public int deleteProduct(String productId) {
        int result = productDAO.deleteByProductId(productId);
        if (result > 0) {
            storeUserSyncService.deleteProduct(productId);
        }
        return result;
    }
}