import { message } from 'ant-design-vue'
import router from './router'
import { useLoginUserStore } from './stores/loginUser'

//是否为首次获取用户信息
let firstFetchLoginUser = true
//路由守卫，页面发生跳转都要经过这里
router.beforeEach(async (to, from, next) => {
  const loginUserStore = useLoginUserStore()

  let loginUser = loginUserStore.loginUser

  if (firstFetchLoginUser) {
    await loginUserStore.fetchLoginUser()
    loginUser = loginUserStore.loginUser
    firstFetchLoginUser = false
  }

  const toUrl = to.fullPath
  if (toUrl.startsWith('/admin')) {
    if (!loginUser || loginUser.userRole !== 'admin') {
      message.error('您没有权限访问该页面')
      next(`/user/login?redirect=${to.fullPath}`)
      return
    }
  }
  next()
})
