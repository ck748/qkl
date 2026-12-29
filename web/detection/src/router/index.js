import Vue from 'vue'
import VueRouter from 'vue-router'
import Home from "@/views/Home.vue";

// 解决导航栏或者底部导航tabBar中的vue-router在3.0版本以上频繁点击菜单报错的问题。
const originalPush = VueRouter.prototype.push
VueRouter.prototype.push = function push (location) {
    return originalPush.call(this, location).catch(err => err)
}

Vue.use(VueRouter)

const routes = [
    {
        path: '/',
        name: 'Manager',
        component: () => import('../views/login.vue'),
        redirect: '/login',  // 重定向到主页
    },
    { path: '/login', name: 'Login', meta: { name: '登录' }, component: () => import('../views/login.vue') },
    {
        path: '/home',
        name: 'Home',
        component: Home,
        redirect: '/device-manager',
        children: [
            { path: '/tour', redirect: '/tour/process-3d' },//全流程导览默认进入第一个页面
            { path: '/tour/process-3d', name: 'TourProcess3D', meta: { name: '生产全流程 3D', title: '全流程导览 · 生产全流程 3D' }, component: () => import('../components/tourStage.vue') },//新增全流程导览路由
            { path: '/tour/defect-chain', name: 'TourDefectChain', meta: { name: '缺陷链上存证', title: '全流程导览 · 缺陷链上存证' }, component: () => import('../components/tourStage.vue') },//新增全流程导览路由
            { path: '/contract', name: 'Contract', meta: { name: '私有链合约源码', title: '私有链合约源码' }, component: () => import('../components/contract-code.vue') },//新增链上合约源码路由
            { path: '/contract-consortium', name: 'ContractConsortium', meta: { name: '联盟链合约源码', title: '联盟链合约源码' }, component: () => import('../components/contract-consortium.vue') },//新增联盟链合约源码路由
            { path: '/vuln', name: 'VulnList', meta: { name: '漏洞分析' }, component: () => import('../components/vuln-list.vue') },//新增漏洞分析列表路由
            { path: '/vuln/:id', name: 'VulnDetail', meta: { name: '漏洞详情' }, component: () => import('../components/vuln-detail.vue') },//新增漏洞分析详情路由
            { path: '/query', name: 'Query', meta: { name: '溯源查询' }, component: () => import('../components/query.vue') },//新增溯源查询路由
            { path: '/agent-square', name: 'AgentSquare', meta: { name: '智能体广场', title: '智能体广场 · 可信缺陷事件协同闭环' }, component: () => import('../components/agentSquare.vue') },//新增智能体广场路由
            { path: '/Double-stranded', name: 'Double-Stranded', meta: { name: '双链管理' }, component: () => import('../components/Double-stranded.vue') },  //新增加双链管理路由
            { path: '/daping', name: 'Daping', meta: { name: '数据大屏' }, component: () => import('../components/daping.vue') }, // 新增数据大屏路由
            { path: '/picture_detection', name: 'Picture_detection', meta: { name: '图片检测' }, component: () => import('../components/picture_detection.vue') },
            { path: '/dashboard', name: 'Dashboard', meta: { name: '实时检测' }, component: () => import('../components/dashboard.vue') },
            { path: '/dashboard-v2', name: 'DashboardV2', meta: { name: '实时检测新版' }, component: () => import('../components/dashboard-v2.vue') },
            { path: '/device-manager', name: 'DeviceManager', meta: { name: '设备管理' }, component: () => import('../components/deviceManager.vue') },
            { path: '/alarm-list', name: 'AlarmList', meta: { name: '硬件运行日志' }, component: () => import('../components/alarmList.vue') },
            { path: '/chat', name: 'ChatRoom', meta: { name: '协同对话' }, component: () => import('../components/chatRoom.vue') },
            { path: '/agv', name: 'Agv', meta: { name: '数字孪生' }, component: () => import('../components/agvControl.vue') },
            { path: '/annotation', name: 'Annotation', meta: { name: '数据标注' }, component: () => import('../components/annotation.vue') },
            { path: '/charts', name: 'Charts', meta: { name: '检测报表' }, component: () => import('../components/charts.vue') },
            { path: '/warning', name: 'Warning', meta: { name: '异常管理' }, component: () => import('../components/warning.vue') },
            { path: '/log', name: 'Log', meta: { name: '日志管理' }, component: () => import('../components/log.vue') },
            { path: '/apimanager', name: 'apiManager', meta: { name: 'api管理' }, component: () => import('../components/apimanager.vue') },
            { path: '/pwdmanager', name: 'pwdManager', meta: { name: '操作秘钥管理' }, component: () => import('../components/pwdmanager.vue') },
            { path: '/camera', name: 'Camera', meta: { name: '摄像头监控' }, component: () => import('../components/camera.vue') },
            { path: '/person', name: 'Person', meta: { name: '个人中心' }, component: () => import('../components/person.vue') },
            { path: '/password', name: 'Password', meta: { name: '修改密码' }, component: () => import('../components/password.vue') },
        ]
    }
]

const router = new VueRouter({
    mode: 'history',
    base: process.env.BASE_URL,
    routes
})

router.beforeEach((to, from, next) => {
    // to 是到达的路由信息
    // from 是开源的路由信息
    // next 是帮助我们跳转路由的函数
    //let adminPaths = ['/111']
    let user = JSON.parse(localStorage.getItem('useradmin') || '{}')
    next()
    if (user === null) {
        // 如果当前登录的用户不是管理员，然后当前的到达的路径是管理员才有权限访问的路径，那这个时候我就让用户去到一个没有权限的页面，不让他访问实际的页面
        next('/403')
    } else {
        next()
    }
})
export default router