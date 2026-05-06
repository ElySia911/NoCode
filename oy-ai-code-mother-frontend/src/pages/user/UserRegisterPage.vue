<template>
    <div id="userRegisterPage">
        <h2 class="title"> AI 应用生成 - 用户注册</h2>
        <div class="desc">不写一行代码，生成完整应用</div>
        <a-form :model="formState"
            name="basic"
            autocomplete="off"
            @finish="handleSubmit">
            <a-form-item name="userAccount"
                :rules="[{ required: true, message: '请输入账号' }]">
                <a-input v-model:value="formState.userAccount"
                    placeholder="请输入账号" />
            </a-form-item>
            <a-form-item name="userPassword"
                :rules="[
                    { required: true, message: '请输入密码' },
                    { min: 8, message: '密码不能小于 8 位' },
                ]">
                <a-input-password v-model:value="formState.userPassword"
                    placeholder="请输入密码" />
            </a-form-item>
            <a-form-item name="checkPassword"
                :rules="[{ required: true, message: '请确认密码' }, { min: 8, message: '密码不能小于 8 位' },]">
                <a-input-password v-model:value="formState.checkPassword"
                    placeholder="请确认密码" />
            </a-form-item>
            <div class="tips">
                已有账号？
                <RouterLink to="/user/login">去登录</RouterLink>
            </div>
            <a-form-item>
                <a-button type="primary"
                    html-type="submit"
                    style="width: 100%">注册</a-button>
            </a-form-item>
        </a-form>
    </div>
</template>

<script lang="ts" setup>
import { register } from '@/api/userController';
import { message } from 'ant-design-vue';
import { reactive } from 'vue';
import { useRouter } from 'vue-router';

const formState = reactive<API.UserRegisterRequest>({
    userAccount: '',
    userPassword: '',
    checkPassword: '',
})

const router = useRouter()




const handleSubmit = async (values: any) => {
    const res = await register(values)
    if (res.data.code === 0) {
        message.success('注册成功')
        router.push({
            path: '/user/login',
            replace: true
        })
    } else {
        message.error('注册失败，' + res.data.message)
    }
}

</script>

<style scoped>
#userRegisterPage {
    background: white;
    max-width: 720px;
    padding: 24px;
    margin: 24px auto;
}

.title {
    text-align: center;
    margin-bottom: 16px;
}

.desc {
    text-align: center;
    color: #bbb;
    margin-bottom: 16px;
}

.tips {
    text-align: right;
    font-size: 13px;
    margin-bottom: 16px;
    color: #bbb;
}
</style>
