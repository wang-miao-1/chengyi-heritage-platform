package com.chengyi.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.chengyi.common.BizException;
import com.chengyi.dto.CategoryRequest;
import com.chengyi.dto.CategoryVO;
import com.chengyi.entity.Archive;
import com.chengyi.entity.CraftCategory;
import com.chengyi.mapper.ArchiveMapper;
import com.chengyi.mapper.CraftCategoryMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class CategoryService {

    private static final int MAX_LEVEL = 10;

    private final CraftCategoryMapper categoryMapper;
    private final ArchiveMapper archiveMapper;

    public CategoryService(CraftCategoryMapper categoryMapper, ArchiveMapper archiveMapper) {
        this.categoryMapper = categoryMapper;
        this.archiveMapper = archiveMapper;
    }

    public List<CategoryVO> publicList() {
        return sorted(visibleCategories(allCategories())).stream().map(c -> toVO(c, List.of())).toList();
    }

    public List<CategoryVO> publicTree() {
        return buildTree(visibleCategories(allCategories()));
    }

    public List<CategoryVO> adminList() {
        return sorted(allCategories()).stream().map(c -> toVO(c, List.of())).toList();
    }

    public List<CategoryVO> adminTree() {
        return buildTree(allCategories());
    }

    @Transactional
    public CategoryVO create(CategoryRequest request) {
        CraftCategory parent = request.parentId() == null ? null : required(request.parentId());
        int level = parent == null ? 1 : parent.getLevel() + 1;
        if (level > MAX_LEVEL) {
            throw new BizException("分类最多支持 " + MAX_LEVEL + " 级");
        }
        ensureNameAvailable(request.parentId(), request.name(), null);
        CraftCategory category = new CraftCategory();
        category.setParentId(request.parentId());
        category.setName(request.name().trim());
        category.setLevel(level);
        category.setSort(request.sort() == null ? 0 : request.sort());
        category.setEnabled(Boolean.FALSE.equals(request.enabled()) ? 0 : 1);
        categoryMapper.insert(category);
        return toVO(category, List.of());
    }

    @Transactional
    public CategoryVO update(Long id, CategoryRequest request) {
        CraftCategory category = required(id);
        CraftCategory parent = request.parentId() == null ? null : required(request.parentId());
        if (id.equals(request.parentId()) || (parent != null && descendantIds(id, false).contains(parent.getId()))) {
            throw new BizException("不能将分类移动到自身或其子级下");
        }
        if (!Boolean.FALSE.equals(request.enabled()) && parent != null
                && (parent.getEnabled() == null || parent.getEnabled() == 0)) {
            throw new BizException("请先启用父分类");
        }
        int newLevel = parent == null ? 1 : parent.getLevel() + 1;
        int delta = newLevel - category.getLevel();
        List<CraftCategory> all = allCategories();
        Map<Long, List<CraftCategory>> children = childrenOf(all);
        int deepest = deepestLevel(id, children);
        if (deepest + delta > MAX_LEVEL) {
            throw new BizException("移动后分类层级超过 " + MAX_LEVEL + " 级");
        }
        ensureNameAvailable(request.parentId(), request.name(), id);
        category.setParentId(request.parentId());
        category.setName(request.name().trim());
        category.setLevel(newLevel);
        category.setSort(request.sort() == null ? 0 : request.sort());
        category.setEnabled(Boolean.FALSE.equals(request.enabled()) ? 0 : 1);
        categoryMapper.updateById(category);
        if (delta != 0) {
            updateDescendantLevels(id, children, delta);
        }
        if (category.getEnabled() == 0) {
            disableSubtree(id);
        }
        return toVO(category, List.of());
    }

    @Transactional
    public CategoryVO updateStatus(Long id, boolean enabled) {
        CraftCategory category = required(id);
        if (enabled && category.getParentId() != null) {
            CraftCategory parent = required(category.getParentId());
            if (parent.getEnabled() == null || parent.getEnabled() == 0) {
                throw new BizException("请先启用父分类");
            }
        }
        category.setEnabled(enabled ? 1 : 0);
        categoryMapper.updateById(category);
        if (!enabled) {
            disableSubtree(id);
        }
        return toVO(category, List.of());
    }

    @Transactional
    public void delete(Long id) {
        required(id);
        Long children = categoryMapper.selectCount(Wrappers.<CraftCategory>lambdaQuery()
                .eq(CraftCategory::getParentId, id));
        if (children != null && children > 0) {
            throw new BizException(409, "请先删除或迁移全部子分类");
        }
        Long references = archiveMapper.selectCount(Wrappers.<Archive>lambdaQuery()
                .eq(Archive::getCategoryId, id));
        if (references != null && references > 0) {
            throw new BizException(409, "该分类仍被档案引用，请先迁移档案分类");
        }
        categoryMapper.deleteById(id);
    }

    public CraftCategory requiredActive(Long id) {
        CraftCategory category = required(id);
        if (category.getEnabled() == null || category.getEnabled() == 0) {
            throw new BizException("分类已停用");
        }
        Set<Long> visible = visibleCategories(allCategories()).stream().map(CraftCategory::getId)
                .collect(java.util.stream.Collectors.toSet());
        if (!visible.contains(id)) {
            throw new BizException("分类的父级已停用");
        }
        return category;
    }

    public CraftCategory required(Long id) {
        CraftCategory category = categoryMapper.selectById(id);
        if (category == null) {
            throw new BizException(404, "分类不存在");
        }
        return category;
    }

    /** 返回包含自身的全部后代 id；公开筛选时可只保留已启用节点。 */
    public Set<Long> descendantIds(Long id, boolean publicOnly) {
        List<CraftCategory> source = publicOnly ? visibleCategories(allCategories()) : allCategories();
        Map<Long, List<CraftCategory>> children = childrenOf(source);
        Set<Long> ids = new HashSet<>();
        collectIds(id, children, ids);
        return ids;
    }

    private void disableSubtree(Long id) {
        Set<Long> ids = descendantIds(id, false);
        if (ids.size() > 1) {
            categoryMapper.update(null, Wrappers.<CraftCategory>lambdaUpdate()
                    .in(CraftCategory::getId, ids)
                    .set(CraftCategory::getEnabled, 0));
        }
        archiveMapper.update(null, Wrappers.<Archive>lambdaUpdate()
                .in(Archive::getCategoryId, ids)
                .eq(Archive::getStatus, "PUBLISHED")
                .set(Archive::getStatus, "DRAFT"));
    }

    private void ensureNameAvailable(Long parentId, String name, Long excludeId) {
        var query = Wrappers.<CraftCategory>lambdaQuery()
                .eq(CraftCategory::getName, name.trim())
                .ne(excludeId != null, CraftCategory::getId, excludeId);
        if (parentId == null) {
            query.isNull(CraftCategory::getParentId);
        } else {
            query.eq(CraftCategory::getParentId, parentId);
        }
        if (categoryMapper.selectCount(query) > 0) {
            throw new BizException(409, "同级分类名称已存在");
        }
    }

    private List<CraftCategory> allCategories() {
        return categoryMapper.selectList(null);
    }

    private List<CraftCategory> visibleCategories(List<CraftCategory> all) {
        Map<Long, List<CraftCategory>> children = childrenOf(all);
        List<CraftCategory> visible = new ArrayList<>();
        collectVisible(null, children, visible);
        return visible;
    }

    private void collectVisible(Long parentId, Map<Long, List<CraftCategory>> children,
                                List<CraftCategory> visible) {
        for (CraftCategory child : children.getOrDefault(parentId, List.of())) {
            if (child.getEnabled() != null && child.getEnabled() == 1) {
                visible.add(child);
                collectVisible(child.getId(), children, visible);
            }
        }
    }

    private List<CategoryVO> buildTree(List<CraftCategory> source) {
        Map<Long, List<CraftCategory>> children = childrenOf(source);
        return buildChildren(null, children);
    }

    private List<CategoryVO> buildChildren(Long parentId, Map<Long, List<CraftCategory>> children) {
        return sorted(children.getOrDefault(parentId, List.of())).stream()
                .map(c -> toVO(c, buildChildren(c.getId(), children)))
                .toList();
    }

    private void collectIds(Long id, Map<Long, List<CraftCategory>> children, Set<Long> ids) {
        if (!ids.add(id)) {
            return;
        }
        for (CraftCategory child : children.getOrDefault(id, List.of())) {
            collectIds(child.getId(), children, ids);
        }
    }

    private int deepestLevel(Long id, Map<Long, List<CraftCategory>> children) {
        CraftCategory current = categoryMapper.selectById(id);
        int deepest = current == null ? 0 : current.getLevel();
        for (CraftCategory child : children.getOrDefault(id, List.of())) {
            deepest = Math.max(deepest, deepestLevel(child.getId(), children));
        }
        return deepest;
    }

    private void updateDescendantLevels(Long id, Map<Long, List<CraftCategory>> children, int delta) {
        for (CraftCategory child : children.getOrDefault(id, List.of())) {
            child.setLevel(child.getLevel() + delta);
            categoryMapper.updateById(child);
            updateDescendantLevels(child.getId(), children, delta);
        }
    }

    private Map<Long, List<CraftCategory>> childrenOf(List<CraftCategory> categories) {
        Map<Long, List<CraftCategory>> result = new HashMap<>();
        for (CraftCategory category : categories) {
            result.computeIfAbsent(category.getParentId(), key -> new ArrayList<>()).add(category);
        }
        return result;
    }

    private List<CraftCategory> sorted(List<CraftCategory> categories) {
        return categories.stream().sorted(Comparator.comparing(CraftCategory::getSort,
                        Comparator.nullsLast(Integer::compareTo))
                .thenComparing(CraftCategory::getId)).toList();
    }

    private CategoryVO toVO(CraftCategory category, List<CategoryVO> children) {
        return new CategoryVO(category.getId(), category.getParentId(), category.getName(),
                category.getLevel(), category.getSort(),
                category.getEnabled() != null && category.getEnabled() == 1, children);
    }
}
