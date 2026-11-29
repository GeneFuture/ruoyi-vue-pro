import request from '@/sheep/request';

const CertUpdateApi = {
  // 当前可报名的合格证更新月班
  getCurrentSession: () => {
    return request({
      url: '/maritime/cert-update/session/current',
      method: 'GET',
      custom: { showLoading: false },
    });
  },

  // 可报名月班列表（切换批次）
  getSessionList: () => {
    return request({
      url: '/maritime/cert-update/session/list',
      method: 'GET',
      custom: { showLoading: false },
    });
  },

  // 指定月班详情
  getSession: (id) => {
    return request({
      url: '/maritime/cert-update/session/get',
      method: 'GET',
      params: { id },
      custom: { showLoading: false },
    });
  },
};

export default CertUpdateApi;
