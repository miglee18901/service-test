package org.example.controller;

import org.example.dao.ChangeStatusRequest;
import org.example.dao.CronjobExecutionRequest;
import org.example.dao.CronjobExecutionResponse;
import org.example.service.CronjobExecutionService;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import java.util.stream.Collectors;

@RestController
public class CronjobExecutionController extends BaseResponseApi implements CronjobExecutionApi {
    private static final Set<String> ALLOWED_SORTS = new HashSet<>(Arrays.asList(
            "id", "status", "cronjob.id", "executionInfo.id", "executionInfo.executionName"));
    private final CronjobExecutionService service;

    public CronjobExecutionController(CronjobExecutionService service) {
        this.service = service;
    }

    @Override
    public BaseResponse create(CronjobExecutionRequest request) {
        CronjobExecutionResponse response = service.create(request);
        return new BaseResponse(HttpStatus.OK.value(), "Created successfully", response);
    }

    @Override
    public BaseResponse findById(Long id) {
        return new BaseResponse(HttpStatus.OK.value(), "Success", service.findById(id));
    }

    @Override
    public BaseResponse search(
            String keyword,
            Long cronjobId,
            Long executionInfoId,
            String executionInfoName,
            Boolean status,
            Pageable pageable) {
        return new BaseResponse(HttpStatus.OK.value(), "Success",
                service.search(keyword, cronjobId, executionInfoId, executionInfoName, status, resolvePageable(pageable)));
    }

    @Override
    public BaseResponse update(Long id, CronjobExecutionRequest request) {
        return new BaseResponse(HttpStatus.OK.value(), "Updated successfully", service.update(id, request));
    }

    @Override
    public BaseResponse delete(Long id) {
        service.delete(id);
        return new BaseResponse(HttpStatus.OK.value(), "Deleted successfully", null);
    }

    @Override
    public BaseResponse changeStatus(Long id, ChangeStatusRequest request) {
        return new BaseResponse(HttpStatus.OK.value(), "Status updated successfully", service.changeStatus(id, request));
    }

    private Pageable resolvePageable(Pageable pageable) {
        if (pageable.getPageNumber() < 0 || pageable.getPageSize() < 1 || pageable.getPageSize() > 100) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Page must be >= 0 and size must be between 1 and 100");
        }
        Sort sort = Sort.by(pageable.getSort().stream().map(this::resolveSort).collect(Collectors.toList()));
        return PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), sort);
    }

    private Sort.Order resolveSort(Sort.Order order) {
        String property = order.getProperty();
        switch (property) {
            case "executionInfoId":
                return order.withProperty("executionInfo.id");
            case "executionInfoName":
                return order.withProperty("executionInfo.executionName");
            default:
                if (!ALLOWED_SORTS.contains(property)) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unsupported sort property: " + property);
                }
                return order;
        }
    }
}
