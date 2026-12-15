package com.mybatisgx.ext.executor;

import com.mybatisgx.context.DaoMethodManager;
import com.mybatisgx.model.BatchParamInfo;
import com.mybatisgx.model.MethodInfo;
import com.mybatisgx.model.MethodParamInfo;
import org.apache.ibatis.binding.MapperMethod;
import org.apache.ibatis.cache.CacheKey;
import org.apache.ibatis.cursor.Cursor;
import org.apache.ibatis.executor.BatchResult;
import org.apache.ibatis.executor.Executor;
import org.apache.ibatis.mapping.BoundSql;
import org.apache.ibatis.mapping.MappedStatement;
import org.apache.ibatis.reflection.MetaObject;
import org.apache.ibatis.session.ResultHandler;
import org.apache.ibatis.session.RowBounds;
import org.apache.ibatis.transaction.Transaction;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;

public class MybatisgxBatchExecutor implements Executor {

    private final Executor delegate;

    public MybatisgxBatchExecutor(Executor delegate) {
        this.delegate = delegate;
    }

    @Override
    public int update(MappedStatement ms, Object parameter) throws SQLException {
        MethodInfo methodInfo = DaoMethodManager.getMethodInfo(ms);
        if (methodInfo.getBatch()) {
            BatchParamInfo batchParamInfo = methodInfo.getBatchParamInfo();
            MethodParamInfo dataParamInfo = batchParamInfo.getDataParamInfo();
            MethodParamInfo sizeParamInfo = batchParamInfo.getSizeParamInfo();
            String batchItemName = dataParamInfo.getBatchItemName();

            MapperMethod.ParamMap<Object> mapperMethodParamMap = (MapperMethod.ParamMap<Object>) parameter;
            Collection<?> batchDataCollection = (Collection) mapperMethodParamMap.get(dataParamInfo.getArgName());
            int batchSize = (int) mapperMethodParamMap.get(sizeParamInfo.getArgName());
            List<?> batchDataList = (batchDataCollection instanceof List) ? (List<?>) batchDataCollection : new ArrayList<>(batchDataCollection);
            for (int i = 0; i < batchDataList.size(); i++) {
                Object batchData = batchDataList.get(i);
                // 每次传入只含当前项的参数 Map，避免参数处理器遍历到原始批量集合
                MapperMethod.ParamMap<Object> batchItemParamMap = new MapperMethod.ParamMap<>();
                for (Map.Entry<String, Object> entry : mapperMethodParamMap.entrySet()) {
                    if (!batchItemName.equals(entry.getKey()) && entry.getValue() != batchDataCollection) {
                        batchItemParamMap.put(entry.getKey(), entry.getValue());
                    }
                }
                batchItemParamMap.put(batchItemName, batchData);
                this.delegate.update(ms, batchItemParamMap);
                if ((i + 1) % batchSize == 0 || (i + 1) == batchDataList.size()) {
                    this.flushStatements();
                    this.clearLocalCache();
                }
            }
            return batchDataList.size();
        } else {
            return this.delegate.update(ms, parameter);
        }
    }

    @Override
    public <E> List<E> query(MappedStatement ms, Object parameter, RowBounds rowBounds, ResultHandler resultHandler, CacheKey cacheKey, BoundSql boundSql) throws SQLException {
        return this.delegate.query(ms, parameter, rowBounds, resultHandler, cacheKey, boundSql);
    }

    @Override
    public <E> List<E> query(MappedStatement ms, Object parameter, RowBounds rowBounds, ResultHandler resultHandler) throws SQLException {
        return this.delegate.query(ms, parameter, rowBounds, resultHandler);
    }

    @Override
    public <E> Cursor<E> queryCursor(MappedStatement ms, Object parameter, RowBounds rowBounds) throws SQLException {
        return this.delegate.queryCursor(ms, parameter, rowBounds);
    }

    @Override
    public List<BatchResult> flushStatements() throws SQLException {
        return this.delegate.flushStatements();
    }

    @Override
    public void commit(boolean required) throws SQLException {
        this.delegate.commit(required);
    }

    @Override
    public void rollback(boolean required) throws SQLException {
        this.delegate.rollback(required);
    }

    @Override
    public CacheKey createCacheKey(MappedStatement ms, Object parameterObject, RowBounds rowBounds, BoundSql boundSql) {
        return this.delegate.createCacheKey(ms, parameterObject, rowBounds, boundSql);
    }

    @Override
    public boolean isCached(MappedStatement ms, CacheKey key) {
        return this.delegate.isCached(ms, key);
    }

    @Override
    public void clearLocalCache() {
        this.delegate.clearLocalCache();
    }

    @Override
    public void deferLoad(MappedStatement ms, MetaObject resultObject, String property, CacheKey key, Class<?> targetType) {
        this.delegate.deferLoad(ms, resultObject, property, key, targetType);
    }

    @Override
    public Transaction getTransaction() {
        return this.delegate.getTransaction();
    }

    @Override
    public void close(boolean forceRollback) {
        this.delegate.close(forceRollback);
    }

    @Override
    public boolean isClosed() {
        return this.delegate.isClosed();
    }

    @Override
    public void setExecutorWrapper(Executor executor) {
        this.delegate.setExecutorWrapper(executor);
    }
}
