package com.oy.oyaicodemother.util;

import java.io.File;
import java.io.FileFilter;
import java.util.Comparator;

public class DirectoryTreePrinterUtils {


    /**
     * 目录树结构，递归生成目录树
     *
     * @param directory  要遍历的文件夹的绝对路径
     * @param prefix     缩进前缀
     * @param isLast     是否是父目录里的最后一个子项
     * @param fileFilter 过滤器
     *
     */
    public static String directoryTree(String directory, String prefix, boolean isLast, FileFilter fileFilter) {
        // 1.初始化拼接器 + 校验文件夹的合法性
        StringBuilder sb = new StringBuilder();
        File dir = new File(directory);
        if (!dir.exists() || !dir.isDirectory()) { // 判断dir指向的是否存在且是否为文件夹
            return dir.getName() + " 目录不存在或不是有效目录";
        }
        // 2.listFiles()接收一个过滤器。作用：取出目录里所有的 文件夹 + 文件，通过过滤器筛选后存进files数组（无序）
        File[] files = dir.listFiles(fileFilter);

        if (files == null) return ""; // 为空返回空字符串

        //  3.拼接当前目录的展示行，初始prefix是空字符串，isLast为false，所以拼接：├── vue_project_123\n
        sb.append(prefix + (isLast ? "└── " : "├── ") + dir.getName() + "\n");

        // 4.对数组进行排序：sort(files,排序规则)，先对数组执行comparing，再执行thenComparing
        java.util.Arrays.sort(files, Comparator
                .comparing((File f) -> !f.isDirectory())  // f 代表当前遍历到的文件夹或者文件，isDirectory判断是否为文件夹，文件夹返回true取反得false = 0，文件返回false取反得true = 1，所以文件夹一定全部排在文件前面 => ["B文件夹","A文件夹","a文件.txt","1文件.txt"]
                .thenComparing(File::getName)); // 再通过文件夹或文件的名字根据字母顺序再排一次 => [ "A文件夹", "B文件夹",  "1文件.txt", "a文件.txt" ]

        // 5.递归处理排序好的数组，遇到文件夹，进去执行一遍同样的逻辑，遇到文件，直接打印
        for (int i = 0; i < files.length; i++) {
            boolean last = (i == files.length - 1); //判断当前遍历到的文件夹或者文件是不是数组最后一个元素
            String newPrefix = prefix + (isLast ? "    " : "│   "); // 计算缩进：新的缩进 = 原来的缩进 + （如果我是最后一个，就"    "；否则"│   "）
            // 判断当前遍历的元素是否为文件夹，是则递归处理，否则拼接起来
            if (files[i].isDirectory()) {
                // 递归处理子目录
                sb.append(directoryTree(files[i].getPath(), newPrefix, last, fileFilter));
            } else {
                // 不是文件夹，则处理文件
                sb.append(newPrefix + (last ? "└── " : "├── ") + files[i].getName());
            }
            if (i != files.length - 1) {
                sb.append("\n");
            }
        }
        return sb.toString();
    }


    /**
     *
     * @param directory  文件夹的绝对路径
     * @param fileFilter 文件过滤器，用于过滤不需要的文件
     * @return 目录树结构字符串
     */
    public static String directoryTree(String directory, FileFilter fileFilter) {
        // 调用上面 4 参数递归方法
        return directoryTree(directory, "", false, fileFilter);
    }


    public static String directoryTree(String directory, boolean isLast) {
        return directoryTree(directory, "", isLast, null);
    }


    public static String directoryTree(String directory) {
        return directoryTree(directory, "", false, null);
    }

}

/*

├── vue_project_371134319344807936
│ ├── src
│ │ ├── components
│ │ │ └── SlotMachine.vue
│ │ ├── pages
│ │ │ ├── GamePage.vue
│ │ │ ├── HomePage.vue
│ │ │ └── RulesPage.vue
│ │ ├── router
│ │ │ └── index.js
│ │ ├── App.vue
│ │ └── main.js
│ ├── index.html
│ ├── package.json
│ └── vite.config.js

 */