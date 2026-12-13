import request from '@/sheep/request';

const ContactApi = {
  // 企业微信客服 / 联系二维码配置（公开接口，不需要登录）
  getConfig: () => {
    return request({
      url: '/maritime/contact/config',
      method: 'GET',
      custom: {
        auth: false,
        showLoading: false,
        showError: false,
      },
    });
  },
};

export default ContactApi;
