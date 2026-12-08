
package app.service.impl;

import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Service;

import app.dao.ProductCategoryDAO;
import app.entity.ProductCategory;
import app.service.ProductCategoryService;
import app.service.StoreUserSyncService;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class ProductCategoryServiceImpl implements ProductCategoryService {

    private final ProductCategoryDAO productCategoryDAO;
    private final StoreUserSyncService storeUserSyncService;

    @Override
    public int saveCategory(ProductCategory category) {
        int result = productCategoryDAO.save(category);
        if (result > 0) {
            storeUserSyncService.syncCategory(category);
        }
        return result;
    }

    @Override
    public List<ProductCategory> getAllCategories() {
        return productCategoryDAO.findAll();
    }

    @Override
    public Optional<ProductCategory> getCategoryById(String categoryId) {
        return productCategoryDAO.findByCategoryId(categoryId);
    }

    @Override
    public List<ProductCategory> getCategoriesByVendorId(String vendorId) {
        return productCategoryDAO.findByVendorId(vendorId);
    }

    @Override
    public int updateCategory(ProductCategory category) {
        int result = productCategoryDAO.update(category);
        if (result > 0) {
            storeUserSyncService.syncCategory(category);
        }
        return result;
    }

    @Override
    public int deleteCategory(String categoryId) {
        int result = productCategoryDAO.deleteByCategoryId(categoryId);
        if (result > 0) {
            storeUserSyncService.deleteCategory(categoryId);
        }
        return result;
    }
}