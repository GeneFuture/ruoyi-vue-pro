import { defineStore } from 'pinia';

const modal = defineStore('modal', {
  state: () => ({
    auth: '', // 授权弹框 wechatLogin|mpAuthorization
    menu: false, // 快捷菜单弹框
  }),
});

export default modal;
