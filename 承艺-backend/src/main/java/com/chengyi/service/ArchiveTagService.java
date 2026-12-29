package com.chengyi.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.chengyi.common.BizException;
import com.chengyi.dto.PageResult;
import com.chengyi.dto.TagRequest;
import com.chengyi.dto.TagVO;
import com.chengyi.entity.Archive;
import com.chengyi.entity.ArchiveTag;
import com.chengyi.mapper.ArchiveMapper;
import com.chengyi.mapper.ArchiveTagMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class ArchiveTagService {

    private static final int MAX_PAGE_SIZE = 100;

    private final ArchiveTagMapper tagMapper;
    private final ArchiveMapper archiveMapper;

    public ArchiveTagService(ArchiveTagMapper tagMapper, ArchiveMapper archiveMapper) {
        this.tagMapper = tagMapper;
        this.archiveMapper = archiveMapper;
    }

    public List<TagVO> publicList() {
        return tagMapper.selectList(Wrappers.<ArchiveTag>lambdaQuery()
                        .eq(ArchiveTag::getEnabled, 1)
                        .orderByAsc(ArchiveTag::getSort).orderByAsc(ArchiveTag::getId))
                .stream().map(this::toVO).toList();
    }

    public PageResult<TagVO> adminPage(String keyword, int page, int size) {
        String value = keyword == null ? null : keyword.trim();
        Page<ArchiveTag> result = tagMapper.selectPage(
                new Page<>(Math.max(page, 1), Math.min(Math.max(size, 1), MAX_PAGE_SIZE)),
                Wrappers.<ArchiveTag>lambdaQuery()
                        .like(value != null && !value.isEmpty(), ArchiveTag::getName, value)
                        .orderByAsc(ArchiveTag::getSort).orderByDesc(ArchiveTag::getId));
        return new PageResult<>(result.getRecords().stream().map(this::toVO).toList(),
                result.getTotal(), result.getCurrent(), result.getSize());
    }

    @Transactional
    public TagVO create(TagRequest request) {
        String name = normalizeName(request.name());
        ensureNameAvailable(name, null);
        ArchiveTag tag = new ArchiveTag();
        tag.setName(name);
        tag.setSort(request.sort() == null ? 0 : request.sort());
        tag.setEnabled(Boolean.FALSE.equals(request.enabled()) ? 0 : 1);
        tagMapper.insert(tag);
        return toVO(tag);
    }

    @Transactional
    public TagVO update(Long id, TagRequest request) {
        ArchiveTag tag = required(id);
        String name = normalizeName(request.name());
        ensureNameAvailable(name, id);
        if (!tag.getName().equals(name)) {
            LambdaQueryWrapper<Archive> query = Wrappers.lambdaQuery();
            applyExactCsvMatch(query, tag.getName());
            for (Archive archive : archiveMapper.selectList(query)) {
                String tags = Arrays.stream(archive.getTags().split(",", -1))
                        .map(token -> token.equals(tag.getName()) ? name : token)
                        .collect(Collectors.joining(","));
                archive.setTags(tags);
                archiveMapper.updateById(archive);
            }
        }
        tag.setName(name);
        tag.setSort(request.sort() == null ? 0 : request.sort());
        tag.setEnabled(Boolean.FALSE.equals(request.enabled()) ? 0 : 1);
        tagMapper.updateById(tag);
        return toVO(tag);
    }

    @Transactional
    public TagVO updateStatus(Long id, boolean enabled) {
        ArchiveTag tag = required(id);
        tag.setEnabled(enabled ? 1 : 0);
        tagMapper.updateById(tag);
        return toVO(tag);
    }

    @Transactional
    public void delete(Long id) {
        ArchiveTag tag = required(id);
        LambdaQueryWrapper<Archive> query = Wrappers.lambdaQuery();
        applyExactCsvMatch(query, tag.getName());
        Long references = archiveMapper.selectCount(query);
        if (references != null && references > 0) {
            throw new BizException(409, "该标签仍被档案引用，请先迁移档案标签");
        }
        tagMapper.deleteById(id);
    }

    public void requireActive(List<String> names) {
        if (names == null || names.isEmpty()) return;
        Set<String> expected = new HashSet<>(names);
        Set<String> active = new HashSet<>(tagMapper.selectList(Wrappers.<ArchiveTag>lambdaQuery()
                        .in(ArchiveTag::getName, expected).eq(ArchiveTag::getEnabled, 1))
                .stream().map(ArchiveTag::getName).toList());
        if (!active.equals(expected)) {
            throw new BizException("提交的标签不存在或已停用");
        }
    }

    /** MySQL 与 PostgreSQL 均支持参数化 LIKE 和标准 ESCAPE，且严格限定逗号边界。 */
    public static void applyExactCsvMatch(LambdaQueryWrapper<Archive> query, String rawName) {
        String name = rawName.trim();
        String escaped = escapeLike(name);
        query.and(wrapper -> wrapper.eq(Archive::getTags, name)
                .or().apply("tags LIKE {0} ESCAPE '!'", escaped + ",%")
                .or().apply("tags LIKE {0} ESCAPE '!'", "%," + escaped)
                .or().apply("tags LIKE {0} ESCAPE '!'", "%," + escaped + ",%"));
    }

    private static String escapeLike(String value) {
        return value.replace("!", "!!").replace("%", "!%").replace("_", "!_");
    }

    private ArchiveTag required(Long id) {
        ArchiveTag tag = tagMapper.selectById(id);
        if (tag == null) throw new BizException(404, "标签不存在");
        return tag;
    }

    private String normalizeName(String raw) {
        String name = raw == null ? "" : raw.trim();
        if (name.isEmpty() || name.length() > 30) {
            throw new BizException("标签名称须为 1～30 个字符");
        }
        if (name.contains(",")) throw new BizException("标签名称不能包含逗号");
        return name;
    }

    private void ensureNameAvailable(String name, Long excludeId) {
        Long count = tagMapper.selectCount(Wrappers.<ArchiveTag>lambdaQuery()
                .eq(ArchiveTag::getName, name)
                .ne(excludeId != null, ArchiveTag::getId, excludeId));
        if (count != null && count > 0) throw new BizException(409, "标签名称已存在");
    }

    private TagVO toVO(ArchiveTag tag) {
        return new TagVO(tag.getId(), tag.getName(), tag.getEnabled() != null && tag.getEnabled() == 1,
                tag.getSort(), tag.getCreatedAt(), tag.getUpdatedAt());
    }
}
