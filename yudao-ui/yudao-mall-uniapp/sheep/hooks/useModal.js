import $store from '@/sheep/store';

// 打开授权弹框（小程序端只保留微信登录）
export function showAuthModal(type = 'wechatLogin') {
  const modal = $store('modal');
  // #ifdef H5
  closeAuthModal();
  setTimeout(() => {
    modal.$patch((state) => {
      state.auth = type;
    });
  }, 200);
  // #endif

  // #ifndef H5
  modal.$patch((state) => {
    state.auth = type;
  });
  // #endif
}

// 关闭授权弹框
export function closeAuthModal() {
  $store('modal').$patch((state) => {
    state.auth = '';
  });
}

// 打开快捷菜单
export function showMenuTools() {
  $store('modal').$patch((state) => {
    state.menu = true;
  });
}

// 关闭快捷菜单
export function closeMenuTools() {
  $store('modal').$patch((state) => {
    state.menu = false;
  });
}
